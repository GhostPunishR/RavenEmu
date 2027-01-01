/* Host-side AAudio boundary tests: no Android audio hardware is simulated. */
#include "audio_pipeline.h"
#include "aaudio_driver.h"
#include <aaudio/AAudio.h>
#include <math.h>
#include <pthread.h>
#include <sched.h>
#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define CHECK(c) do { if (!(c)) { fprintf(stderr, "%s:%d: %s\n", __FILE__, __LINE__, #c); return 0; } } while (0)

struct AAudioStreamStruct { int unused; };
struct AAudioStreamBuilderStruct { int unused; };
static struct AAudioStreamStruct fake_stream;
static struct AAudioStreamBuilderStruct fake_builder;
static AAudioStream_dataCallback callback;
static void *callback_user;
static int native_rate = 48000, format = AAUDIO_FORMAT_PCM_I16, channels = 2;
static int burst = 192, buffer_capacity = 4096, buffer_size = 4096;
static int requested_rate, requested_share, requested_perf, requested_channels;
static int start_error, starts, pauses, closes, waits, stuck;
static AAudioStream_errorCallback error_callback;
static void *error_user;
static int open_error, opens;
static int late_count;
static aaudio_stream_state_t state;

aaudio_result_t AAudio_createStreamBuilder(AAudioStreamBuilder **b) { *b = &fake_builder; return AAUDIO_OK; }
void AAudioStreamBuilder_setDirection(AAudioStreamBuilder *b, int32_t x) { (void)b; (void)x; }
void AAudioStreamBuilder_setSharingMode(AAudioStreamBuilder *b, int32_t x) { (void)b; requested_share = x; }
void AAudioStreamBuilder_setPerformanceMode(AAudioStreamBuilder *b, int32_t x) { (void)b; requested_perf = x; }
void AAudioStreamBuilder_setFormat(AAudioStreamBuilder *b, int32_t x) { (void)b; (void)x; }
void AAudioStreamBuilder_setChannelCount(AAudioStreamBuilder *b, int32_t x) { (void)b; requested_channels = x; }
void AAudioStreamBuilder_setSampleRate(AAudioStreamBuilder *b, int32_t x) { (void)b; requested_rate = x; }
void AAudioStreamBuilder_setDataCallback(AAudioStreamBuilder *b, AAudioStream_dataCallback cb, void *u) { (void)b; callback = cb; callback_user = u; }
void AAudioStreamBuilder_setErrorCallback(AAudioStreamBuilder *b, AAudioStream_errorCallback cb, void *u) { (void)b; error_callback = cb; error_user = u; }
aaudio_result_t AAudioStreamBuilder_openStream(AAudioStreamBuilder *b, AAudioStream **s) {
    (void)b; opens++;
    if (open_error) { *s = NULL; return open_error; }
    *s = &fake_stream; state = AAUDIO_STREAM_STATE_PAUSED; return AAUDIO_OK;
}
aaudio_result_t AAudioStreamBuilder_delete(AAudioStreamBuilder *b) { (void)b; return AAUDIO_OK; }
int32_t AAudioStream_getSampleRate(AAudioStream *s) { (void)s; return native_rate; }
int32_t AAudioStream_getFormat(AAudioStream *s) { (void)s; return format; }
int32_t AAudioStream_getChannelCount(AAudioStream *s) { (void)s; return channels; }
int32_t AAudioStream_getFramesPerBurst(AAudioStream *s) { (void)s; return burst; }
int32_t AAudioStream_getBufferCapacityInFrames(AAudioStream *s) { (void)s; return buffer_capacity; }
int32_t AAudioStream_getBufferSizeInFrames(AAudioStream *s) { (void)s; return buffer_size; }
aaudio_result_t AAudioStream_setBufferSizeInFrames(AAudioStream *s, int32_t n) { (void)s; buffer_size = n; return n; }
int32_t AAudioStream_getXRunCount(AAudioStream *s) { (void)s; return late_count; }
aaudio_result_t AAudioStream_requestStart(AAudioStream *s) { (void)s; starts++; state = AAUDIO_STREAM_STATE_STARTED; return start_error; }
aaudio_result_t AAudioStream_requestPause(AAudioStream *s) { (void)s; pauses++; state = AAUDIO_STREAM_STATE_PAUSED; return AAUDIO_OK; }
aaudio_result_t AAudioStream_requestStop(AAudioStream *s) { (void)s; state = AAUDIO_STREAM_STATE_STOPPING; return AAUDIO_OK; }
aaudio_stream_state_t AAudioStream_getState(AAudioStream *s) { (void)s; return state; }
aaudio_result_t AAudioStream_waitForStateChange(AAudioStream *s, aaudio_stream_state_t before, aaudio_stream_state_t *after, int64_t timeout) {
    (void)s; (void)before;
    if (timeout != 50000000) return -1;
    waits++;
    if (!stuck) state = AAUDIO_STREAM_STATE_STOPPED;
    *after = state;
    return AAUDIO_OK;
}
aaudio_result_t AAudioStream_close(AAudioStream *s) { (void)s; closes++; state = AAUDIO_STREAM_STATE_CLOSED; return AAUDIO_OK; }
int __android_log_print(int p, const char *tag, const char *message, ...) { (void)p; (void)tag; (void)message; return 0; }

static void consume(int16_t *out, int frames) { callback(&fake_stream, callback_user, out, frames); }
static void defaults(void) {
    raven_audio_close();
    raven_audio_set_output(1, 100);
    // Exact conversion counts: the rate control has its own scenarios.
    raven_audio_set_rate_control(0.0);
    // Exact linear values; the sinc has its own scenario here and its own test.
    raven_audio_set_resampler(RAVEN_AUDIO_RESAMPLER_LINEAR);
    raven_audio_set_speed(1.0);
    // Exact values; the start fade has its own scenario.
    raven_audio_set_startup_fade(0);
    raven_audio_set_reserve(0);
    open_error = opens = late_count = 0;
    native_rate = 48000; format = AAUDIO_FORMAT_PCM_I16; channels = 2;
    burst = 192; buffer_capacity = buffer_size = 4096;
    start_error = starts = pauses = closes = waits = stuck = 0;
}

static int open_and_device_negotiation(void) {
    defaults();
    CHECK(raven_audio_open(44100));
    CHECK(requested_rate == AAUDIO_UNSPECIFIED);
    CHECK(requested_channels == 2 && requested_share == AAUDIO_SHARING_MODE_SHARED);
    CHECK(requested_perf == AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    CHECK(buffer_size == 384 && starts == 1);
    raven_audio_close(); CHECK(waits == 1 && closes == 1);
    CHECK(!raven_audio_open(NAN)); CHECK(!raven_audio_open(0)); CHECK(!raven_audio_open(200000));
    channels = 1; CHECK(!raven_audio_open(48000)); CHECK(closes == 2);
    channels = 2; native_rate = 0; CHECK(!raven_audio_open(48000));
    native_rate = 48000; start_error = AAUDIO_ERROR_DISCONNECTED;
    CHECK(!raven_audio_open(48000)); CHECK(!raven_aaudio_running());
    return 1;
}

static int rates_chunks_and_silence(void) {
    defaults(); CHECK(raven_audio_open(44100));
    int16_t samples[882 * 2], out[1200 * 2];
    for (int i = 0; i < 882; ++i) { samples[i * 2] = (int16_t)(1000 + i); samples[i * 2 + 1] = (int16_t)(-1000 - i); }
    raven_audio_write(samples, 441); raven_audio_write(samples + 882, 441);
    memset(out, 0x7f, sizeof(out)); consume(out, 1200);
    int count = 0;
    for (int i = 0; i < 1200; ++i) {
        if (out[i * 2]) { CHECK(out[i * 2 + 1] == -out[i * 2]); count++; }
        else CHECK(out[i * 2 + 1] == 0);
    }
    CHECK(count == 959);
    CHECK(out[0] == 1000 && out[1] == -1000);
    raven_audio_close(); native_rate = 44100; CHECK(raven_audio_open(48000));
    raven_audio_write(samples, 480); consume(out, 1200); count = 0;
    for (int i = 0; i < 1200; ++i) if (out[i * 2]) count++;
    CHECK(count == 441);
    return 1;
}

static int pause_discards_old_audio_without_erasing_fresh_samples(void) {
    defaults(); int rate = 0; CHECK(raven_aaudio_open(&rate));
    raven_aaudio_push(11, -11); raven_aaudio_push(12, -12);
    raven_aaudio_set_running(0); raven_aaudio_push(99, -99);
    raven_aaudio_set_running(1); raven_aaudio_push(21, -21); raven_aaudio_push(22, -22);
    int16_t out[8]; consume(out, 4);
    CHECK(out[0] == 21 && out[1] == -21 && out[2] == 22 && out[3] == -22);
    CHECK(out[4] == 0 && out[5] == 0 && out[6] == 0 && out[7] == 0);
    raven_aaudio_set_running(0); consume(out, 4);
    for (int i = 0; i < 8; ++i) CHECK(out[i] == 0);
    raven_aaudio_set_running(1); raven_aaudio_push(31, -31); consume(out, 4);
    CHECK(out[0] == 31 && out[1] == -31);
    int before = starts; raven_aaudio_set_running(1); CHECK(starts == before);
    return 1;
}

static int bounded_queue_wrap_and_stop(void) {
    defaults(); int rate; CHECK(raven_aaudio_open(&rate));
    for (int i = 0; i < 40000; ++i) raven_aaudio_push(1, -1);
    int16_t out[4096 * 2]; consume(out, 4096);
    int count = 0;
    for (int i = 0; i < 4096; ++i) if (out[i * 2]) { CHECK(out[i * 2 + 1] == -1); count++; }
    CHECK(count == 2688); // 64ms at 48kHz, minus the 384 device frames.
    for (int lap = 0; lap < 300; ++lap) {
        for (int i = 0; i < 256; ++i) raven_aaudio_push((int16_t)(i + 1), (int16_t)(-i - 1));
        consume(out, 256);
        for (int i = 0; i < 256; ++i) CHECK(out[i * 2] == i + 1 && out[i * 2 + 1] == -i - 1);
    }
    stuck = 1; waits = 0; raven_audio_close(); CHECK(waits == 4 && closes == 1);
    defaults(); burst = -1; buffer_capacity = 192; CHECK(raven_audio_open(48000)); CHECK(buffer_size == 192);
    return 1;
}

static int output_gain_mute_pause_and_reopen(void) {
    defaults(); CHECK(raven_audio_open(48000));
    const int16_t constant[] = {1000, -1000, 1000, -1000, 1000, -1000};
    int16_t out[8];
    raven_audio_write(constant, 3); // Pending old gain must not leak forward.
    raven_audio_set_output(1, 50);
    raven_audio_write(constant, 3); consume(out, 3);
    for (int i = 0; i < 3; ++i) CHECK(out[i * 2] == 500 && out[i * 2 + 1] == -500);
    const int before_starts = starts, before_pauses = pauses;
    raven_audio_write(constant, 3);
    raven_audio_set_output(0, 50);
    raven_audio_write(constant, 3); consume(out, 3);
    for (int i = 0; i < 6; ++i) CHECK(out[i] == 0);
    CHECK(raven_aaudio_running() && starts == before_starts && pauses == before_pauses);
    raven_audio_set_running(0);
    raven_audio_set_output(1, 50); // Output preference cannot resume lifecycle.
    CHECK(!raven_aaudio_running() && starts == before_starts);
    raven_audio_write(constant, 3); consume(out, 3);
    for (int i = 0; i < 6; ++i) CHECK(out[i] == 0);
    raven_audio_set_running(1);
    raven_audio_write(constant, 3); consume(out, 3);
    CHECK(out[0] == 500 && out[1] == -500);
    raven_audio_close(); CHECK(raven_audio_open(48000));
    raven_audio_write(constant, 3); consume(out, 3);
    CHECK(out[0] == 500 && out[1] == -500); // Preference survives stream reopen.
    raven_audio_set_output(1, 0); raven_audio_write(constant, 3); consume(out, 3);
    for (int i = 0; i < 6; ++i) CHECK(out[i] == 0);
    raven_audio_set_output(1, -200); raven_audio_write(constant, 3); consume(out, 3);
    for (int i = 0; i < 6; ++i) CHECK(out[i] == 0);
    raven_audio_set_output(1, 1000); raven_audio_write(constant, 3); consume(out, 3);
    CHECK(out[0] == 1000 && out[1] == -1000);

    raven_audio_close(); CHECK(raven_audio_open(48000));
    raven_audio_set_output(1, 50);
    const int16_t extremes[] = {32767, -32768, 1001, -1001, -1, 1, 0, 0};
    raven_audio_write(extremes, 4); consume(out, 4);
    CHECK(out[0] == 16384 && out[1] == -16384);
    CHECK(out[2] == 501 && out[3] == -501);
    CHECK(out[4] == -1 && out[5] == 1 && out[6] == 0 && out[7] == 0);
    return 1;
}

static _Atomic int consumer_stop;
static int consumer_bad;
static size_t consumer_samples;
static void *concurrent_consumer(void *unused) {
    (void)unused;
    int16_t out[128 * 2];
    while (!atomic_load_explicit(&consumer_stop, memory_order_acquire)) {
        consume(out, 128);
        for (int i = 0; i < 128; ++i) {
            if (!((out[i * 2] == 0 && out[i * 2 + 1] == 0) ||
                    (out[i * 2] == 1000 && out[i * 2 + 1] == -1000) ||
                    (out[i * 2] == 500 && out[i * 2 + 1] == -500))) consumer_bad = 1;
            if (out[i * 2]) consumer_samples++;
        }
        sched_yield();
    }
    return NULL;
}
static int producer_and_callback_run_concurrently(void) {
    defaults(); CHECK(raven_audio_open(48000));
    atomic_store(&consumer_stop, 0); consumer_bad = 0; consumer_samples = 0;
    pthread_t consumer;
    CHECK(pthread_create(&consumer, NULL, concurrent_consumer, NULL) == 0);
    int16_t samples[64 * 2];
    for (int i = 0; i < 64; ++i) { samples[i * 2] = 1000; samples[i * 2 + 1] = -1000; }
    for (int i = 0; i < 4096; ++i) {
        if (i % 32 == 0) { raven_audio_set_running(0); raven_audio_set_running(1); }
        if (i % 16 == 0) raven_audio_set_output((i / 16) % 3 != 0, (i / 16) % 2 ? 50 : 100);
        raven_audio_write(samples, 64);
        sched_yield();
    }
    atomic_store_explicit(&consumer_stop, 1, memory_order_release);
    CHECK(pthread_join(consumer, NULL) == 0);
    CHECK(!consumer_bad && consumer_samples > 0);
    return 1;
}

static int rate_adjust_steers_towards_a_half_full_queue(void) {
    CHECK(raven_audio_rate_adjust(0, 2688, 0.005) == 1.005);
    CHECK(raven_audio_rate_adjust(2688, 2688, 0.005) == 0.995);
    CHECK(raven_audio_rate_adjust(1344, 2688, 0.005) == 1.0);
    CHECK(raven_audio_rate_adjust(99999, 2688, 0.005) == 0.995);
    CHECK(raven_audio_rate_adjust(0, 0, 0.005) == 1.0);
    CHECK(raven_audio_rate_adjust(0, 2688, 0.0) == 1.0);
    return 1;
}

/* A device whose clock runs `consumed`/800 against the emulation's: 800 core
 * frames per draw at 48 kHz, the device taking what it takes. Returns the
 * frames of silence the device had to play after the first draws. */
static int device_clock(double consumed, uint32_t *final_fill) {
    CHECK(raven_audio_open(48000));
    int16_t samples[800 * 2], out[900 * 2];
    for (int i = 0; i < 800; ++i) { samples[i * 2] = 1000; samples[i * 2 + 1] = -1000; }
    double owed = 0.0;
    int silence = 0;
    for (int draw = 0; draw < 3000; ++draw) {
        raven_audio_write(samples, 800);
        owed += consumed;
        const int take = (int)owed;
        owed -= take;
        consume(out, take);
        if (draw >= 10) for (int i = 0; i < take; ++i) if (!out[i * 2]) silence++;
    }
    raven_aaudio_fill(final_fill, NULL);
    return silence;
}

static int rate_control_absorbs_a_device_clock_drift(void) {
    uint32_t fill = 0, limit = 0;
    // The device 0.2 % faster, far more than two real clocks differ: without
    // control the queue runs dry, crackling.
    defaults();
    CHECK(device_clock(801.6, &fill) > 0);
    defaults(); raven_audio_set_rate_control(RAVEN_AUDIO_RATE_CONTROL);
    CHECK(device_clock(801.6, &fill) == 0);
    raven_aaudio_fill(NULL, &limit);
    CHECK(fill > 0 && fill < limit);
    // The device 0.2 % slower: without control the queue fills up and
    // drops samples; with it, it stays below its limit.
    defaults();
    device_clock(798.4, &fill); raven_aaudio_fill(NULL, &limit);
    CHECK(fill >= limit - 800);
    defaults(); raven_audio_set_rate_control(RAVEN_AUDIO_RATE_CONTROL);
    CHECK(device_clock(798.4, &fill) == 0);
    raven_aaudio_fill(NULL, &limit);
    CHECK(fill > limit / 2 && fill < limit - 800);
    return 1;
}

static int a_reserve_is_filled_before_the_sound_starts(void) {
    defaults(); raven_audio_set_reserve(80);
    CHECK(raven_audio_open(48000));
    uint32_t queued = 0, limit = 0;
    raven_aaudio_fill(&queued, &limit);
    CHECK(limit == 7680);  // twice the reserve: the rate control keeps it half full
    int16_t out[960 * 2];
    for (int i = 0; i < 3839; ++i) raven_aaudio_push(960, -960);
    consume(out, 192);
    for (int i = 0; i < 192; ++i) CHECK(out[i * 2] == 0);
    raven_aaudio_fill(&queued, NULL); CHECK(queued == 3839);  // waiting, not lost
    raven_aaudio_push(960, -960);
    for (int block = 0; block < 4; ++block) {
        consume(out, 960);
        for (int i = 0; i < 960; ++i) {
            // It rises over 4 ms, 192 frames: no click where a silence ends.
            const int level = block || i >= 192 ? 960 : i * 5;
            CHECK(out[i * 2] == level && out[i * 2 + 1] == -level);
        }
    }
    // Exactly emptied, it still flows; dry, its last frame fades out as long.
    raven_aaudio_push(1920, -1920); consume(out, 192);
    CHECK(out[0] == 1920);
    for (int i = 1; i < 192; ++i) CHECK(out[i * 2] == (192 - i) * 10 && out[i * 2 + 1] == -(192 - i) * 10);
    // Then it waits for the reserve again.
    for (int i = 0; i < 960; ++i) raven_aaudio_push(7, -7);
    consume(out, 192); CHECK(out[0] == 0 && out[191 * 2] == 0);
    for (int i = 0; i < 2880; ++i) raven_aaudio_push(7, -7);
    consume(out, 192); CHECK(out[0] <= 1 && out[191 * 2] == 6);
    consume(out, 192); CHECK(out[0] == 7 && out[191 * 2] == 7);
    // Back from a pause, it fills again.
    raven_audio_set_running(0); raven_audio_set_running(1);
    raven_aaudio_push(8, -8); consume(out, 192); CHECK(out[0] == 0);
    // Bounded, and for the next stream only: without one, sound starts at once.
    raven_audio_set_reserve(100000);
    raven_audio_close(); CHECK(raven_audio_open(48000));
    raven_aaudio_fill(NULL, &limit); CHECK(limit == 48000 * 2 * RAVEN_AUDIO_RESERVE_MAX_MS / 1000);
    raven_audio_set_reserve(0);
    raven_aaudio_push(9, -9); consume(out, 1); CHECK(out[0] == 0);
    raven_audio_close(); CHECK(raven_audio_open(48000));
    raven_aaudio_push(9, -9); consume(out, 1); CHECK(out[0] == 9);
    return 1;
}

/* A core as the Nintendo 64's on a phone: 20 ms frames, one in four taking
 * 68 ms and the three others 4, against a device pulling 4 ms at a time.
 * Returns how many times the sound was cut after the first second. */
static int cuts_with_uneven_frames(void) {
    int16_t samples[960 * 2], out[192 * 2];
    for (int i = 0; i < 960; ++i) { samples[i * 2] = 1000; samples[i * 2 + 1] = -1000; }
    int cuts = 0, silent = 0;
    for (int ms = 4; ms < 30000; ms += 4) {
        if (ms % 80 >= 68 || ms % 80 == 0) raven_audio_write(samples, 960);
        consume(out, 192);
        int now_silent = 0;
        for (int i = 0; i < 192; ++i) now_silent |= !out[i * 2];
        if (ms > 1000 && now_silent && !silent) ++cuts;
        silent = now_silent;
    }
    return cuts;
}

static int a_reserve_rides_over_uneven_frames(void) {
    defaults(); raven_audio_set_rate_control(RAVEN_AUDIO_RATE_CONTROL);
    CHECK(raven_audio_open(48000));
    CHECK(cuts_with_uneven_frames() > 100);  // one at each slow frame, or nearly
    defaults(); raven_audio_set_rate_control(RAVEN_AUDIO_RATE_CONTROL);
    raven_audio_set_reserve(80);
    CHECK(raven_audio_open(48000));
    CHECK(cuts_with_uneven_frames() == 0);
    return 1;
}

static int the_stretch_starts_before_the_queue_runs_dry(void) {
    // For an 80 ms reserve, 3840 frames, in a queue of 7680.
    CHECK(raven_audio_stretch_wanted(3840, 7680) == 0);
    CHECK(raven_audio_stretch_wanted(2880, 7680) == 0 && raven_audio_stretch_wanted(5760, 7680) == 0);
    CHECK(raven_audio_stretch_wanted(2879, 7680) == 961 && raven_audio_stretch_wanted(0, 7680) == 3840);
    CHECK(raven_audio_stretch_wanted(5761, 7680) == -961 && raven_audio_stretch_wanted(7680, 7680) == -2880);
    CHECK(raven_audio_stretch_wanted(0, 0) == 0);
    return 1;
}

/* A 440 Hz note from a core giving `core_ms` of sound every `real_ms`, for
 * ten seconds. Returns the cuts after the first second, and the largest
 * step between two frames. */
static int cuts_at_a_speed(int core_ms, int real_ms, int *jump, uint32_t *highest) {
    static int64_t position;
    int16_t samples[48 * 40 * 2], out[192 * 2];
    int cuts = 0, before = 0;
    *jump = 0; *highest = 0;
    for (int ms = 4; ms < 10000; ms += 4) {
        if (ms % real_ms == 0) {
            for (int i = 0; i < 48 * core_ms; ++i, ++position) {
                const double value = 10000.0 * sin(2.0 * 3.14159265358979323846 * 440.0 * (double)position / 48000.0);
                samples[i * 2] = samples[i * 2 + 1] = (int16_t)lrint(value);
            }
            raven_audio_write(samples, (size_t)(48 * core_ms));
        }
        uint32_t queued = 0;
        raven_aaudio_fill(&queued, NULL);
        consume(out, 192);
        if (ms > 1000) {
            if (queued < 192) ++cuts;
            if (queued > *highest) *highest = queued;
            for (int i = 0; i < 192; ++i) {
                const int step = abs(out[i * 2] - (i ? out[i * 2 - 2] : before));
                if (step > *jump) *jump = step;
            }
        }
        before = out[191 * 2];
    }
    return cuts;
}

static int a_late_game_keeps_its_sound(void) {
    int jump = 0;
    uint32_t highest = 0;
    defaults(); raven_audio_set_rate_control(RAVEN_AUDIO_RATE_CONTROL);
    raven_audio_set_reserve(80);
    CHECK(raven_audio_open(48000));
    // 20 ms of sound every 24 ms: a game at 83 % of its speed. The note's own
    // steps reach 576: a cut, or a join out of tune, would show above them.
    CHECK(cuts_at_a_speed(20, 24, &jump, &highest) == 0);
    CHECK(jump < 700);
    // Caught up, what was added is taken back: the delay stays short.
    CHECK(cuts_at_a_speed(20, 20, &jump, &highest) == 0);
    CHECK(jump < 700 && highest <= 3840 * 3 / 2 + 960);
    // Ahead for a while, the sound is shortened instead of dropped.
    CHECK(cuts_at_a_speed(24, 20, &jump, &highest) == 0);
    CHECK(jump < 700 && highest < 7680);
    return 1;
}

/* A frame `stall_ms` late, and what it owes, then `ms` of a 60 Hz game, the
 * device pulling as much. The queue's limit afterwards. */
static uint32_t stall_then_play(int stall_ms, int ms) {
    static const int16_t samples[800 * 2] = {0};
    int16_t out[192 * 2];
    uint32_t limit = 0;
    for (int at = 4; at <= stall_ms; at += 4) consume(out, 192);
    for (int owed = stall_ms * 60 / 1000; owed > 0; --owed) raven_audio_write(samples, 800);
    for (int at = 4; at <= ms; at += 4) {
        if (at * 60 / 1000 != (at - 4) * 60 / 1000) raven_audio_write(samples, 800);
        consume(out, 192);
    }
    raven_aaudio_fill(NULL, &limit);
    return limit;
}

static int late_games_get_a_longer_queue(void) {
    const uint32_t shortest = 48 * 64 - 384, step = 48 * 32;
    defaults();
    raven_audio_set_rate_control(RAVEN_AUDIO_RATE_CONTROL);
    CHECK(raven_audio_open(48000));
    CHECK(stall_then_play(0, 10000) == shortest);
    /* A cut, then another long after: two accidents. */
    CHECK(stall_then_play(80, 40000) == shortest);
    CHECK(stall_then_play(80, 5000) == shortest);
    /* One more five seconds later: longer, and three times at most. */
    CHECK(stall_then_play(80, 5000) == shortest + step);
    uint32_t limit = 0;
    for (int i = 0; i < 20; ++i) limit = stall_then_play(400, 5000);
    CHECK(limit == shortest + 3 * step);
    CHECK(raven_audio_open(48000)); /* the next game starts short again */
    CHECK(stall_then_play(0, 5000) == shortest);
    return 1;
}

/* What no delay hides: a game too slow without a pause, and one whose reserve
 * already waits for its late frames. */
static int a_longer_queue_is_not_for_every_cut(void) {
    defaults();
    CHECK(raven_audio_open(48000));
    uint32_t limit = 0;
    for (int i = 0; i < 100; ++i) limit = stall_then_play(80, 200);
    CHECK(limit == 48 * 64 - 384);
    raven_audio_set_reserve(80);
    CHECK(raven_audio_open(48000));
    const uint32_t reserved = stall_then_play(0, 2000);
    for (int i = 0; i < 10; ++i) limit = stall_then_play(400, 5000);
    CHECK(limit == reserved);
    return 1;
}

static int a_busy_phone_gets_a_longer_device_buffer(void) {
    defaults(); CHECK(raven_audio_open(48000));
    late_count = 3; /* while the sound starts */
    stall_then_play(0, 10000);
    CHECK(buffer_size == 384);
    late_count = 5; /* one burst more, however many cuts */
    stall_then_play(0, 1000);
    CHECK(buffer_size == 384 + 192);
    for (int i = 0; i < 20; ++i) { ++late_count; stall_then_play(0, 1000); }
    CHECK(buffer_size == 384 + 4 * 192);
    /* Never past what the device holds. */
    defaults(); buffer_capacity = 500; CHECK(raven_audio_open(48000));
    stall_then_play(0, 2000);
    for (int i = 0; i < 5; ++i) { ++late_count; stall_then_play(0, 1000); }
    CHECK(buffer_size == 500);
    return 1;
}

/* Fast forward: a 440 Hz note from a core giving `frames` of 800 samples in a
 * row every `real_ms`, then the normal speed again. */
static int fast_forward_scenario(int frames, int real_ms, int reserve, int resampler) {
    int16_t samples[800 * 2], out[192 * 2];
    int64_t position = 0;
    int cuts = 0, full = 0, jump = 0, before = 0, rises = 0, heard = 0;
    defaults();
    raven_audio_set_rate_control(RAVEN_AUDIO_RATE_CONTROL);
    raven_audio_set_resampler(resampler);
    raven_audio_set_reserve(reserve);
    CHECK(raven_audio_open(48000));
    for (int ms = 4; ms < 12000; ms += 4) {
        /* One second as usual, eight fast, and the usual again. */
        const int fast = ms > 1000 && ms <= 9000;
        raven_audio_set_fast_forward(fast);
        if (fast ? ms % real_ms == 0 : ms * 60 / 1000 != (ms - 4) * 60 / 1000) {
            for (int frame = 0; frame < (fast ? frames : 1); ++frame) {
                for (int i = 0; i < 800; ++i, ++position) {
                    const double value = 10000.0 * sin(2.0 * 3.14159265358979323846 * 440.0 * (double)position / 48000.0);
                    samples[i * 2] = samples[i * 2 + 1] = (int16_t)lrint(value);
                }
                raven_audio_write(samples, 800);
            }
        }
        uint32_t queued = 0, limit = 0;
        raven_aaudio_fill(&queued, &limit);
        consume(out, 192);
        if (ms > 1200) {
            if (queued < 192) ++cuts;
            if (queued >= limit) ++full;
            for (int i = 0; i < 192; ++i) {
                const int previous = i ? out[i * 2 - 2] : before, step = abs(out[i * 2] - previous);
                if (step > jump) jump = step;
                if (ms <= 9000) { ++heard; rises += previous < 0 && out[i * 2] >= 0; }
            }
        }
        before = out[191 * 2];
    }
    raven_audio_set_fast_forward(0);
    const double hz = rises * 48000.0 / heard;
    if (cuts || full || jump >= 700 || fabs(hz - 440.0) > 4.0)
        fprintf(stderr, "fast forward %d frames every %d ms: %d cuts, %d full, jump %d, %.1f Hz\n",
                frames, real_ms, cuts, full, jump, hz);
    /* The note's own steps reach 576: lost samples, or a join out of tune, would show above them. */
    return !cuts && !full && jump < 700 && fabs(hz - 440.0) <= 4.0;
}

static int fast_forward_plays_pieces_at_their_pitch(void) {
    CHECK(fast_forward_scenario(4, 16, 0, RAVEN_AUDIO_RESAMPLER_LINEAR));
    CHECK(fast_forward_scenario(4, 16, 0, RAVEN_AUDIO_RESAMPLER_SINC));
    CHECK(fast_forward_scenario(2, 16, 0, RAVEN_AUDIO_RESAMPLER_LINEAR));
    CHECK(fast_forward_scenario(8, 20, 0, RAVEN_AUDIO_RESAMPLER_LINEAR));
    /* A Nintendo 64 game, its picture every other refresh and its reserve. */
    CHECK(fast_forward_scenario(3, 32, 80, RAVEN_AUDIO_RESAMPLER_SINC));
    CHECK(fast_forward_scenario(12, 48, 80, RAVEN_AUDIO_RESAMPLER_LINEAR));
    /* One too heavy for it, at its speed or a little late: as without. */
    CHECK(fast_forward_scenario(1, 16, 80, RAVEN_AUDIO_RESAMPLER_SINC));
    CHECK(fast_forward_scenario(1, 20, 80, RAVEN_AUDIO_RESAMPLER_LINEAR));
    return 1;
}

static int the_display_speed_reaches_the_resampler(void) {
    defaults(); CHECK(raven_audio_open(48000));
    // Locked on a 60 Hz screen, a GBA game runs 0.46 % fast: its 48000 core
    // samples a second must still fill only 48000 device samples.
    raven_audio_set_speed(60.0 / 59.727500569606);
    int16_t samples[480 * 2], out[600 * 2];
    for (int i = 0; i < 480; ++i) { samples[i * 2] = 1000; samples[i * 2 + 1] = -1000; }
    int produced = 0;
    for (int chunk = 0; chunk < 100; ++chunk) {
        raven_audio_write(samples, 480);
        uint32_t queued = 0; raven_aaudio_fill(&queued, NULL);
        consume(out, (int)queued);
        for (uint32_t i = 0; i < queued; ++i) if (out[i * 2]) produced++;
    }
    CHECK(produced >= 47779 && produced <= 47783); // 48000 / 1.004562
    raven_audio_set_speed(5.0); // nonsense: the console's own speed
    raven_audio_write(samples, 480);
    uint32_t queued = 0; raven_aaudio_fill(&queued, NULL);
    CHECK(queued >= 479 && queued <= 481);
    return 1;
}

static int a_lost_device_is_reopened_with_its_pause_state(void) {
    defaults(); CHECK(raven_audio_open(44100));
    CHECK(!raven_aaudio_lost() && !raven_audio_recover());
    void *first = error_user;
    error_callback(&fake_stream, first, AAUDIO_ERROR_DISCONNECTED);
    CHECK(raven_aaudio_lost());
    const int before_opens = opens, before_closes = closes;
    CHECK(raven_audio_recover());
    CHECK(opens == before_opens + 1 && closes == before_closes + 1);
    CHECK(!raven_aaudio_lost() && raven_aaudio_running());
    // A late report from the stream already replaced changes nothing.
    error_callback(&fake_stream, first, AAUDIO_ERROR_DISCONNECTED);
    CHECK(!raven_aaudio_lost() && !raven_audio_recover());
    // Paused when lost: paused when reopened.
    raven_audio_set_running(0);
    error_callback(&fake_stream, error_user, AAUDIO_ERROR_DISCONNECTED);
    CHECK(raven_audio_recover());
    CHECK(!raven_aaudio_running());
    raven_audio_set_running(1);
    CHECK(raven_aaudio_running());
    // No device yet: try again about once a second, not on every draw.
    error_callback(&fake_stream, error_user, AAUDIO_ERROR_DISCONNECTED);
    open_error = AAUDIO_ERROR_DISCONNECTED;
    const int failed_from = opens;
    CHECK(!raven_audio_recover());
    for (int draw = 0; draw < 60; ++draw) CHECK(!raven_audio_recover());
    CHECK(opens == failed_from + 1);
    open_error = 0;
    CHECK(raven_audio_recover());
    CHECK(opens == failed_from + 2 && raven_aaudio_running());
    // Sound flows again through the reopened stream.
    const int16_t constant[] = {700, -700, 700, -700};
    int16_t out[4];
    raven_audio_write(constant, 2); consume(out, 1);
    CHECK(out[0] == 700 && out[1] == -700);
    // A closed session is not reopened.
    error_callback(&fake_stream, error_user, AAUDIO_ERROR_DISCONNECTED);
    raven_audio_close();
    const int closed_opens = opens;
    CHECK(!raven_audio_recover() && opens == closed_opens);
    return 1;
}

/* Frames a 32768 Hz constant becomes at 48 kHz, each checked exact. */
static int constant_frames(int16_t level, int gain_percent) {
    int16_t constant[300 * 2], out[1200 * 2];
    for (int i = 0; i < 300; ++i) { constant[i * 2] = level; constant[i * 2 + 1] = (int16_t)-level; }
    raven_audio_write(constant, 150); raven_audio_write(constant + 300, 150);
    memset(out, 0x7f, sizeof(out)); consume(out, 1200);
    const int16_t expected = (int16_t)(level * gain_percent / 100);
    int count = 0;
    for (int i = 0; i < 1200; ++i) {
        if (!out[i * 2] && !out[i * 2 + 1]) continue;
        if (out[i * 2] != expected || out[i * 2 + 1] != -expected) return -1;
        ++count;
    }
    return count;
}

static int the_sinc_keeps_the_cadence_the_level_and_the_gain(void) {
    defaults(); CHECK(raven_audio_open(32768));
    const int linear = constant_frames(1000, 100);
    CHECK(linear > 400);
    raven_audio_set_resampler(RAVEN_AUDIO_RESAMPLER_SINC);
    CHECK(constant_frames(1000, 100) == linear);  /* same cadence, constant exact */
    raven_audio_set_output(1, 50);
    const int going_on = constant_frames(1000, 50);  /* the stream goes on, no frame primes it */
    CHECK(going_on > linear && going_on <= linear + 2);
    raven_audio_close(); CHECK(raven_audio_open(32768));
    CHECK(constant_frames(-3000, 50) == linear);  /* the choice outlives the stream */
    raven_audio_set_resampler(RAVEN_AUDIO_RESAMPLER_LINEAR);
    CHECK(constant_frames(1000, 50) == linear);
    return 1;
}

/* Writes `frames` of one level through the 1:1 linear path and reads as
 * many device frames back; the left channel is kept, the right checked. */
static int level_run(int16_t level, int frames, int16_t *left) {
    int16_t in[256 * 2], out[256 * 2];
    for (int done = 0; done < frames; done += 256) {
        const int n = frames - done < 256 ? frames - done : 256;
        for (int i = 0; i < n; ++i) { in[i * 2] = level; in[i * 2 + 1] = (int16_t)-level; }
        raven_audio_write(in, (size_t)n);
        memset(out, 0, sizeof(out));
        consume(out, n);
        for (int i = 0; i < n; ++i) {
            if (out[i * 2 + 1] != -out[i * 2]) return 0;
            left[done + i] = out[i * 2];
        }
    }
    return 1;
}

static int the_start_fade_rises_from_the_first_sound(void) {
    defaults();
    raven_audio_set_startup_fade(RAVEN_AUDIO_STARTUP_FADE_MS);
    CHECK(raven_audio_open(48000));
    static int16_t left[12000];
    const int fade = 48000 * RAVEN_AUDIO_STARTUP_FADE_MS / 1000;  /* 8640 device frames */
    /* A silent start does not use the fade up. */
    CHECK(level_run(0, 2000, left));
    for (int i = 0; i < 2000; ++i) CHECK(left[i] == 0);
    /* The linear path keeps its first frame aside: the sound starts one frame
     * later, at nothing, then rises without a step to the full level. */
    CHECK(level_run(10000, 10000, left));
    CHECK(left[0] == 0 && left[1] == 0);
    int previous = 0;
    for (int i = 1; i <= fade; ++i) {
        CHECK(left[i] >= previous && left[i] <= 10000);  /* the last frames round to it */
        CHECK(left[i] - previous <= 2);  /* smooth: under 2 steps a frame */
        previous = left[i];
    }
    CHECK(abs(left[1 + fade / 4] - 1464) <= 2);  /* a quarter: 0.5 - 0.5 cos(pi / 4) */
    CHECK(abs(left[1 + fade / 2] - 5000) <= 2);  /* half way, half the level */
    CHECK(left[fade - 100] < 10000);
    for (int i = fade + 1; i < 10000; ++i) CHECK(left[i] == 10000);
    /* Back from a pause, it rises again; the volume applies after it. */
    raven_audio_set_running(0); raven_audio_set_running(1);
    raven_audio_set_output(1, 50);
    CHECK(level_run(10000, 10000, left));
    CHECK(left[1] == 0 && left[fade / 2 + 1] > 2400 && left[fade / 2 + 1] < 2600);
    CHECK(left[fade + 2] == 5000);
    /* Off: the first sound is whole, and the choice outlives the stream. */
    raven_audio_set_output(1, 100);
    raven_audio_set_startup_fade(0);
    raven_audio_close(); CHECK(raven_audio_open(48000));
    CHECK(level_run(10000, 300, left));
    CHECK(left[1] == 10000);
    raven_audio_set_startup_fade(RAVEN_AUDIO_STARTUP_FADE_MS);
    raven_audio_close(); CHECK(raven_audio_open(48000));
    CHECK(level_run(10000, 300, left));
    CHECK(left[1] == 0 && left[299] < 1000);  /* a new game rises too */
    return 1;
}

int main(void) {
    int okay = open_and_device_negotiation() && rates_chunks_and_silence() &&
        pause_discards_old_audio_without_erasing_fresh_samples() && bounded_queue_wrap_and_stop() &&
        output_gain_mute_pause_and_reopen() &&
        producer_and_callback_run_concurrently() &&
        rate_adjust_steers_towards_a_half_full_queue() &&
        rate_control_absorbs_a_device_clock_drift() &&
        a_reserve_is_filled_before_the_sound_starts() &&
        a_reserve_rides_over_uneven_frames() &&
        the_stretch_starts_before_the_queue_runs_dry() &&
        a_late_game_keeps_its_sound() &&
        late_games_get_a_longer_queue() &&
        a_longer_queue_is_not_for_every_cut() &&
        a_busy_phone_gets_a_longer_device_buffer() &&
        fast_forward_plays_pieces_at_their_pitch() &&
        the_display_speed_reaches_the_resampler() &&
        a_lost_device_is_reopened_with_its_pause_state() &&
        the_sinc_keeps_the_cadence_the_level_and_the_gain() &&
        the_start_fade_rises_from_the_first_sound();
    raven_audio_close();
    if (!okay) return 1;
    puts("AAudio subset: 20 scenarios passed (negotiation, resampling, pause, bounds, output settings, SPSC, "
         "rate control, reserve, uneven frames, late game, longer queue, longer device buffer, fast forward, display speed, device loss, sinc, start fade)");
    return 0;
}
