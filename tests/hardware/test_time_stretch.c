#include "time_stretch.h"

#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

/* Longer and shorter sound: the length obtained, the pitch and the level
 * kept, and joins without a jump. Signals are generated here. */
#define CHECK(c) do { if (!(c)) { \
    fprintf(stderr, "%s:%d: %s\n", __FILE__, __LINE__, #c); exit(1); \
} } while (0)

#define PI 3.14159265358979323846
#define RATE 48000
#define BATCH 960
#define MAX_OUT 400000

static raven_stretch stretch;
static int16_t out_left[MAX_OUT], out_right[MAX_OUT];
static size_t out_count;

static void collect(int16_t left, int16_t right, void *user) {
    (void)user;
    CHECK(out_count < MAX_OUT);
    out_left[out_count] = left;
    out_right[out_count++] = right;
}

static void start(void) {
    raven_stretch_reset(&stretch, RATE);
    out_count = 0;
}

/* `frames` of two notes, 220 Hz and its fifth, from frame `from`. */
static void push_notes(size_t from, size_t frames) {
    for (size_t i = from; i < from + frames; ++i) {
        const double t = (double)i / RATE;
        const int16_t value = (int16_t)lrint(6000.0 * sin(2 * PI * 220 * t) + 4000.0 * sin(2 * PI * 330 * t));
        CHECK(raven_stretch_push(&stretch, value, (int16_t)-value));
    }
}

static int largest_jump(void) {
    int jump = 0;
    for (size_t i = 1; i < out_count; ++i) {
        const int step = abs(out_left[i] - out_left[i - 1]);
        if (step > jump) jump = step;
    }
    return jump;
}

static void no_change_is_the_sound_itself(void) {
    start();
    for (size_t batch = 0; batch < 20; ++batch) {
        push_notes(batch * BATCH, BATCH);
        /* Under half a join, a change is not worth one. */
        CHECK(raven_stretch_flush(&stretch, batch % 2 ? 150 : 0, collect, NULL) == 0);
    }
    CHECK(out_count == 20 * BATCH);
    for (size_t i = 0; i < out_count; ++i) {
        const double t = (double)i / RATE;
        CHECK(out_left[i] == (int16_t)lrint(6000.0 * sin(2 * PI * 220 * t) + 4000.0 * sin(2 * PI * 330 * t)));
        CHECK(out_right[i] == -out_left[i]);
    }
}

/* Every batch changed by `change`: the length follows, not the notes. */
static void keeps_the_notes(int change) {
    start();
    push_notes(0, BATCH);
    raven_stretch_flush(&stretch, 0, collect, NULL);
    push_notes(BATCH, BATCH);
    raven_stretch_flush(&stretch, 0, collect, NULL);
    const int untouched = largest_jump();
    long added = 0;
    for (size_t batch = 2; batch < 100; ++batch) {
        push_notes(batch * BATCH, BATCH);
        const int got = raven_stretch_flush(&stretch, change, collect, NULL);
        CHECK(abs(got) >= abs(change) / 2 && abs(got) <= abs(change) * 3 / 2);
        CHECK((got > 0) == (change > 0));
        added += got;
    }
    CHECK((long)out_count == 100 * BATCH + added);
    CHECK(largest_jump() <= untouched + untouched / 5);
    /* A join moves the phase of the notes a little; their pitch, never. */
    double level = 0.0;
    for (size_t i = 0; i < out_count; ++i) level += (double)out_left[i] * out_left[i];
    level = sqrt(level / (double)out_count);
    CHECK(level > 0.95 * sqrt(26e6) && level < 1.02 * sqrt(26e6));
    size_t rises = 0;
    for (size_t i = 1; i < out_count; ++i) rises += out_left[i - 1] < 0 && out_left[i] >= 0;
    /* The two notes together rise through zero 220 times a second. */
    const double hz = (double)rises * RATE / (double)out_count;
    CHECK(hz > 217.0 && hz < 223.0);
}

static void silence_and_short_batches(void) {
    start();
    for (int i = 0; i < BATCH; ++i) CHECK(raven_stretch_push(&stretch, 0, 0));
    const int added = raven_stretch_flush(&stretch, 1000, collect, NULL);
    CHECK(added >= 500 && added <= 1500 && out_count == (size_t)(BATCH + added));
    for (size_t i = 0; i < out_count; ++i) CHECK(out_left[i] == 0 && out_right[i] == 0);
    /* Too short for a join: whole and untouched, both ways. */
    for (int change = -500; change <= 500; change += 1000) {
        out_count = 0;
        for (int i = 0; i < 100; ++i) CHECK(raven_stretch_push(&stretch, 7, 8));
        CHECK(raven_stretch_flush(&stretch, change, collect, NULL) == 0);
        CHECK(out_count == 100 && out_left[99] == 7 && out_right[0] == 8);
    }
    out_count = 0;
    CHECK(raven_stretch_flush(&stretch, 500, collect, NULL) == 0 && out_count == 0);
}

/* Fast forward: of every `batches` played batches, the sound of one. */
static void skims_the_notes(unsigned batches) {
    start();
    push_notes(0, BATCH);
    raven_stretch_flush(&stretch, 0, collect, NULL);
    const int untouched = largest_jump();
    size_t at = BATCH, emitted = BATCH;
    for (int turn = 0; turn < 200; ++turn) {
        push_notes(at, batches * BATCH);
        at += batches * BATCH;
        /* As the queue asks: what is missing for one batch a turn, once it is
         * worth a piece. */
        const size_t target = (size_t)(turn + 2) * BATCH;
        if (emitted + stretch.join > target) continue;
        const unsigned wanted = (unsigned)(target - emitted);
        const unsigned got = raven_stretch_skim(&stretch, wanted, wanted + 2u * stretch.join, collect, NULL);
        CHECK(got >= wanted && got <= wanted + 2u * stretch.join);
        emitted += got;
        CHECK(out_count == emitted);
    }
    CHECK(emitted + stretch.join > 201 * BATCH && emitted <= 201 * BATCH + 2u * stretch.join);
    CHECK(largest_jump() <= untouched + untouched / 5);
    size_t rises = 0;
    double level = 0.0;
    for (size_t i = 1; i < out_count; ++i) {
        rises += out_left[i - 1] < 0 && out_left[i] >= 0;
        level += (double)out_left[i] * out_left[i];
    }
    const double hz = (double)rises * RATE / (double)out_count;
    CHECK(hz > 214.0 && hz < 226.0);
    level = sqrt(level / (double)out_count);
    CHECK(level > 0.93 * sqrt(26e6) && level < 1.02 * sqrt(26e6));
}

static void skims_within_bounds(void) {
    /* No more asked than there is: the sound itself. */
    start();
    push_notes(0, BATCH);
    CHECK(raven_stretch_skim(&stretch, BATCH, 2 * BATCH, collect, NULL) == BATCH && out_count == BATCH);
    push_notes(BATCH, BATCH);
    CHECK(raven_stretch_skim(&stretch, 100000, 200000, collect, NULL) == BATCH && out_count == 2 * BATCH);
    for (size_t i = 0; i < out_count; ++i) {
        const double t = (double)i / RATE;
        CHECK(out_left[i] == (int16_t)lrint(6000.0 * sin(2 * PI * 220 * t) + 4000.0 * sin(2 * PI * 330 * t)));
    }
    /* Shorter than a join, and nothing at all. */
    out_count = 0;
    for (int i = 0; i < 100; ++i) CHECK(raven_stretch_push(&stretch, 7, 8));
    CHECK(raven_stretch_skim(&stretch, 0, 0, collect, NULL) == 100 && out_left[99] == 7);
    CHECK(raven_stretch_skim(&stretch, 50, 60, collect, NULL) == 0 && out_count == 100);
    /* The largest batch of the loudest sound down to a join. */
    out_count = 0;
    unsigned pushed = 0;
    while (raven_stretch_push(&stretch, pushed % 97 < 48 ? 32767 : -32768, pushed % 2 ? 32767 : -32768)) ++pushed;
    CHECK(pushed == RAVEN_STRETCH_MAX_BATCH);
    CHECK(raven_stretch_skim(&stretch, 0, 1000, collect, NULL) == out_count);
    CHECK(out_count >= stretch.join && out_count <= 1000);
    /* A range turned around: its least counts. */
    out_count = 0;
    for (int i = 0; i < 2 * BATCH; ++i) CHECK(raven_stretch_push(&stretch, 100, -100));
    CHECK(raven_stretch_skim(&stretch, 700, 10, collect, NULL) == 700 && out_count == 700);
    /* A rate that makes no sense: the sound goes through. */
    raven_stretch_reset(&stretch, 0.0);
    out_count = 0;
    for (int i = 0; i < BATCH; ++i) CHECK(raven_stretch_push(&stretch, 5, 6));
    CHECK(raven_stretch_skim(&stretch, 10, 20, collect, NULL) == BATCH && out_count == BATCH);
}

/* The loudest sound, the largest batch and absurd wishes: within bounds. */
static void bounds(void) {
    start();
    for (int turn = 0; turn < 6; ++turn) {
        const int change = turn % 2 ? -100000 : 100000;
        out_count = 0;
        unsigned pushed = 0;
        while (raven_stretch_push(&stretch, pushed % 97 < 48 ? 32767 : -32768, pushed % 2 ? 32767 : -32768)) ++pushed;
        CHECK(pushed == RAVEN_STRETCH_MAX_BATCH);
        const int added = raven_stretch_flush(&stretch, change, collect, NULL);
        CHECK(abs(added) <= RATE / 25 && out_count == (size_t)((int)pushed + added));
    }
    /* A rate that makes no sense: the sound goes through. */
    raven_stretch_reset(&stretch, 0.0);
    out_count = 0;
    for (int i = 0; i < BATCH; ++i) CHECK(raven_stretch_push(&stretch, 5, 6));
    CHECK(raven_stretch_flush(&stretch, 500, collect, NULL) == 0 && out_count == BATCH);
    raven_stretch_reset(&stretch, 192000.0);
    CHECK(stretch.longest == RAVEN_STRETCH_MAX_ADDED && stretch.join <= stretch.longest);
}

int main(void) {
    no_change_is_the_sound_itself();
    keeps_the_notes(400);
    keeps_the_notes(1200);
    keeps_the_notes(-400);
    silence_and_short_batches();
    skims_the_notes(2);
    skims_the_notes(4);
    skims_within_bounds();
    bounds();
    puts("Time stretch: length, notes, level, joins, silence, fast forward and bounds passed");
    return 0;
}
