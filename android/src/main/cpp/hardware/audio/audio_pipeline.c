/* RavenEmu core-to-device PCM16 conversion: windowed sinc by default
 * (sinc_resampler.c), or this linear interpolation; both remain covered by
 * the project's GNU AGPL v3 LICENSE. The separate aaudio_driver.c output
 * adapter retains its upstream GPL v3+ license.
 *
 * Dynamic rate control, the idea RetroArch's author published, written for
 * RavenEmu: the device and the emulation run on two clocks, so the queue
 * would slowly fill (samples dropped) or empty (silence), both heard as
 * crackles. Each write corrects the ratio by at most RAVEN_AUDIO_RATE_CONTROL
 * towards a half-full queue: inaudible, and the queue never drifts. The
 * game's speed against the console (the display lock) is applied first.
 *
 * With a reserve, a game that runs late for longer than the reserve lasts has
 * its sound stretched (time_stretch.c) before the queue runs dry, and what
 * was added is taken back once the game has caught up. In fast forward, the
 * sound gathers in the same batch, and a piece of it goes each time the queue
 * has room.
 *
 * The delay starts as short as the phone is said to allow, and grows only on
 * the phones that cut the sound: see adapt(). */
#include "audio_pipeline.h"
#include "aaudio_driver.h"
#include "sinc_resampler.h"
#include "time_stretch.h"

#include <math.h>

/* The first second of a stream says nothing of the next ones. Then, every
 * quarter of a second of sound, a cut of the device lengthens its buffer. Two
 * cuts of the game within half a minute lengthen its queue: one may be an
 * accident, and a game cut without a pause is too slow, which no delay hides. */
#define ADAPT_AFTER_MS 1000.0
#define ADAPT_EVERY_MS 250.0
#define ADAPT_APART_MS 2000.0
#define ADAPT_WITHIN_MS 30000.0
#define ADAPT_QUEUE_MS 32.0
#define ADAPT_QUEUE_STEPS 3
/* Draws between two attempts to reopen a lost device, about a second. */
#define REOPEN_RETRY_DRAWS 60

static double input_rate, output_rate, phase;
static double speed = 1.0, rate_control = RAVEN_AUDIO_RATE_CONTROL;
/* What to reopen after a disconnect, and when to try again. */
static double requested_rate;
static int wanted_running = 1, reopen_pending, reopen_countdown;
static int16_t previous[2];
static int have_previous;
static int output_enabled = 1, output_volume = 100;
static int resampler = RAVEN_AUDIO_RESAMPLER_SINC;
/* Built when the stream opens, for its two rates; NULL table until then. */
static raven_sinc sinc;
/* Only for a stream with a reserve; the others keep their sound untouched. */
static raven_stretch stretch;
static int stretching, reserve_ms;
/* Fast forward, and its sound gathered in the batch: until the first piece
 * after it, which joins what was left to the game. */
static int fast_forward, gathering;
/* Sound given since the stream started, when it was last looked at, and its
 * last cut; the cuts known by then, and how often the queue grew. */
static double given_ms, looked_ms, dry_ms;
static uint32_t known_dry, known_late;
static int queue_steps;
/* The start fade, in device frames: its length, and how far it went. */
static int fade_ms = RAVEN_AUDIO_STARTUP_FADE_MS;
static uint32_t fade_length, fade_frame;

/* Rises again from silence: a new stream, or a stream coming back. */
static void restart_fade(void) {
    fade_frame = 0;
    fade_length = 0;
    if (fade_ms > 0 && output_rate > 0.0) {
        const double frames = output_rate * fade_ms / 1000.0;
        fade_length = frames < 1.0 ? 1u : (uint32_t)lrint(frames);
    }
}

/* Forgets where the stream was: after a pause, or a new filter. */
static void restart_filters(void) {
    phase = 0.0;
    have_previous = 0;
    raven_sinc_reset(&sinc);
    raven_stretch_reset(&stretch, output_rate);
    gathering = fast_forward;
}

/* A stream that starts, or comes back: its first cuts are not counted. */
static void restart_adapting(void) {
    given_ms = looked_ms = 0.0;
    dry_ms = -ADAPT_WITHIN_MS;
}

/* A phone that cuts the sound gets a longer delay, until the next game. A game
 * with a reserve has its own way to wait for late frames, and in fast forward
 * they are late by nature: only the device's cuts count. */
static void adapt(double written_ms) {
    given_ms += written_ms;
    if (given_ms - looked_ms < ADAPT_EVERY_MS) return;
    looked_ms = given_ms;
    const uint32_t dry = raven_aaudio_dry_count(), late = raven_aaudio_late_count();
    const int ran_dry = dry != known_dry, came_late = late > known_late;
    known_dry = dry;
    known_late = late;
    if (given_ms < ADAPT_AFTER_MS) return;
    if (came_late) raven_aaudio_lengthen_device();
    if (!ran_dry || reserve_ms > 0 || gathering) return;
    const double since = given_ms - dry_ms;
    dry_ms = given_ms;
    if (since < ADAPT_APART_MS || since >= ADAPT_WITHIN_MS || queue_steps >= ADAPT_QUEUE_STEPS) return;
    ++queue_steps;
    raven_aaudio_lengthen_queue((uint32_t)(output_rate * ADAPT_QUEUE_MS / 1000.0));
}

static int16_t interpolate(int16_t before, int16_t after, double fraction) {
    double value = (double)before + ((double)after - before) * fraction;
    if (value > 32767.0) value = 32767.0;
    if (value < -32768.0) value = -32768.0;
    return (int16_t)lrint(value);
}

static int16_t apply_gain(int16_t sample, int gain) {
    if (gain == 100) return sample;
    const int scaled = (int)sample * gain;
    // Nearest integer, halves away from zero. Even -32768 * 100 fits int32.
    return (int16_t)((scaled + (scaled >= 0 ? 50 : -50)) / 100);
}

void raven_audio_set_output(int enabled, int volume) {
    enabled = !!enabled;
    if (volume < 0) volume = 0;
    if (volume > 100) volume = 100;
    if (enabled == output_enabled && volume == output_volume) return;
    output_enabled = enabled;
    output_volume = volume;
    raven_aaudio_flush();
}

void raven_audio_set_resampler(int value) {
    value = value == RAVEN_AUDIO_RESAMPLER_LINEAR ? RAVEN_AUDIO_RESAMPLER_LINEAR : RAVEN_AUDIO_RESAMPLER_SINC;
    if (value == resampler) return;
    resampler = value;
    restart_filters();
}

/* 0.5 - 0.5 cos(pi t), rounded half up as the beta did, before the volume. */
static int16_t fade(int16_t sample, double gain) {
    return (int16_t)floor((double)sample * gain + 0.5);
}

static void push_output(int16_t left, int16_t right, int gain) {
    if (fade_frame < fade_length && (fade_frame > 0 || left || right)) {
        static const double pi = 3.14159265358979323846;
        const double rise = 0.5 - 0.5 * cos(pi * (double)fade_frame / (double)fade_length);
        left = fade(left, rise);
        right = fade(right, rise);
        ++fade_frame;
    }
    raven_aaudio_push(apply_gain(left, gain), apply_gain(right, gain));
}

static void push_with_gain(int16_t left, int16_t right, void *user) {
    push_output(left, right, *(const int *)user);
}

/* A frame at the device's rate: straight to the queue, or to the batch that
 * will be stretched or skimmed. */
static void push_converted(int16_t left, int16_t right, void *user) {
    if (!stretching && !gathering) {
        push_with_gain(left, right, user);
    } else if (!raven_stretch_push(&stretch, left, right)) {
        if (gathering) raven_stretch_skim(&stretch, 0, 0, push_with_gain, user);
        else raven_stretch_flush(&stretch, 0, push_with_gain, user);
        raven_stretch_push(&stretch, left, right);
    }
}

void raven_audio_set_fast_forward(int enabled) {
    fast_forward = !!enabled;
    if (fast_forward) gathering = 1;
}

void raven_audio_set_speed(double value) {
    speed = value >= 0.9 && value <= 1.1 ? value : 1.0;
}

void raven_audio_set_rate_control(double delta) {
    rate_control = delta >= 0.0 && delta <= 0.05 ? delta : RAVEN_AUDIO_RATE_CONTROL;
}

double raven_audio_rate_adjust(uint32_t queued, uint32_t limit, double delta) {
    if (!limit || !(delta > 0.0)) return 1.0;
    const double half = limit / 2.0;
    double direction = (half - (double)queued) / half;
    if (direction > 1.0) direction = 1.0;
    if (direction < -1.0) direction = -1.0;
    /* Emptier than half: more output samples per core sample, and back. */
    return 1.0 + delta * direction;
}

static void write_linear(const int16_t *stereo, size_t frames, double step, int *gain) {
    for (size_t i = 0; i < frames; ++i) {
        const int16_t left = stereo[2 * i], right = stereo[2 * i + 1];
        if (!have_previous) {
            previous[0] = left; previous[1] = right;
            have_previous = 1;
            continue;
        }
        while (phase < 1.0) {
            push_converted(interpolate(previous[0], left, phase), interpolate(previous[1], right, phase), gain);
            phase += step;
        }
        phase -= 1.0;
        previous[0] = left; previous[1] = right;
    }
}

int raven_audio_stretch_wanted(uint32_t queued, uint32_t limit) {
    const int level = (int)queued, reserve = (int)(limit / 2u);
    if (level < reserve * 3 / 4) return reserve - level;
    if (level > reserve * 3 / 2) return reserve * 5 / 4 - level;
    return 0;
}

/* Fast forward: a piece of the sound gathered once the queue is down to half,
 * which leaves it time to be refilled, for a join more than half at least. A
 * game too heavy to run faster may even run late: its sound is then stretched. */
static void play_piece(uint32_t queued, uint32_t limit, int *gain) {
    if (queued > limit / 2u) return;
    const uint32_t least = limit / 2u + stretch.join - queued;
    const uint32_t room = limit - queued, most = least + 2u * stretch.join;
    if (stretching && stretch.batch <= least)
        raven_stretch_flush(&stretch, raven_audio_stretch_wanted(queued, limit), push_with_gain, gain);
    else
        raven_stretch_skim(&stretch, least, most < room ? most : room, push_with_gain, gain);
    gathering = fast_forward;
}

void raven_audio_write(const int16_t *stereo, size_t frames) {
    if (!raven_aaudio_running() || !stereo || input_rate <= 0.0 || output_rate <= 0.0) return;
    adapt((double)frames * 1000.0 / input_rate);
    uint32_t queued = 0, limit = 0;
    raven_aaudio_fill(&queued, &limit);
    /* The queue as it will be halfway through this batch. */
    const double nominal = input_rate * speed / output_rate;
    const uint32_t half_batch = (uint32_t)((double)frames / nominal / 2.0);
    const double adjust = raven_audio_rate_adjust(queued + half_batch, limit, rate_control);
    const double step = nominal / adjust;
    int gain = output_enabled ? output_volume : 0;
    if (resampler == RAVEN_AUDIO_RESAMPLER_SINC && sinc.table) {
        raven_sinc_process(&sinc, stereo, frames, step, push_converted, &gain);
    } else {
        write_linear(stereo, frames, step, &gain);
    }
    if (gathering) {
        play_piece(queued, limit, &gain);
    } else if (stretching) {
        const int change = raven_audio_stretch_wanted(queued + half_batch, limit);
        raven_stretch_flush(&stretch, change, push_with_gain, &gain);
    }
}

void raven_audio_set_reserve(int milliseconds) {
    if (milliseconds < 0) milliseconds = 0;
    if (milliseconds > RAVEN_AUDIO_RESERVE_MAX_MS) milliseconds = RAVEN_AUDIO_RESERVE_MAX_MS;
    reserve_ms = milliseconds;
    raven_aaudio_set_reserve((unsigned)milliseconds);
}

int raven_audio_open(double requested) {
    raven_audio_close();
    if (!(requested >= 8000.0 && requested <= 192000.0)) return 0;
    int rate = 0;
    if (!raven_aaudio_open(&rate)) return 0;
    input_rate = requested;
    output_rate = rate;
    requested_rate = requested;
    /* Without memory for the table, linear interpolation carries on. */
    raven_sinc_configure(&sinc, input_rate, output_rate);
    raven_stretch_reset(&stretch, output_rate);
    stretching = reserve_ms > 0;
    gathering = fast_forward;
    known_dry = known_late = 0;
    queue_steps = 0;
    restart_adapting();
    restart_fade();
    return 1;
}

int raven_audio_recover(void) {
    if (!reopen_pending) {
        if (!raven_aaudio_lost()) return 0;
        reopen_pending = 1;
        reopen_countdown = 0;
    }
    if (reopen_countdown > 0) {
        --reopen_countdown;
        return 0;
    }
    const double rate = requested_rate;
    const int run = wanted_running;
    if (rate > 0.0 && raven_audio_open(rate)) {
        raven_audio_set_running(run);
        return 1;
    }
    /* Opening closed everything: keep what to reopen, and wait. */
    requested_rate = rate;
    wanted_running = run;
    reopen_pending = rate > 0.0;
    reopen_countdown = REOPEN_RETRY_DRAWS;
    return 0;
}

void raven_audio_set_running(int running) {
    wanted_running = !!running;
    if (!!running != raven_aaudio_running()) {
        restart_filters();
        restart_adapting();
        // Back from a pause: the sound rises again instead of starting with a click.
        if (running) restart_fade();
    }
    raven_aaudio_set_running(running);
}

void raven_audio_set_startup_fade(int milliseconds) {
    fade_ms = milliseconds > 0 && milliseconds <= 1000 ? milliseconds : 0;
    restart_fade();
}

void raven_audio_close(void) {
    raven_aaudio_close();
    input_rate = output_rate = phase = 0.0;
    have_previous = 0;
    fade_length = fade_frame = 0;
    raven_sinc_free(&sinc);
    requested_rate = 0.0;
    reopen_pending = reopen_countdown = 0;
}
