#include "time_stretch.h"

#include <string.h>

/* One frame in four is enough to find where the sound repeats; the last few
 * frames are then settled one by one. */
#define COARSE 4u

void raven_stretch_reset(raven_stretch *stretch, double rate) {
    memset(stretch, 0, sizeof(*stretch));
    if (!(rate >= 8000.0 && rate <= 192000.0)) return;
    stretch->join = (unsigned)(rate * 0.008);
    stretch->longest = (unsigned)(rate * 0.040);
    if (stretch->longest > RAVEN_STRETCH_MAX_ADDED) stretch->longest = RAVEN_STRETCH_MAX_ADDED;
}

/* The first frame of the batch: those before it were played. */
static int16_t *batch_start(raven_stretch *stretch) { return stretch->sound + 2u * RAVEN_STRETCH_MAX_ADDED; }

int raven_stretch_push(raven_stretch *stretch, int16_t left, int16_t right) {
    if (stretch->batch >= RAVEN_STRETCH_MAX_BATCH) return 0;
    int16_t *frame = batch_start(stretch) + 2u * stretch->batch++;
    frame[0] = left;
    frame[1] = right;
    return 1;
}

/* How much `b` looks like `a` over a join, whatever its loudness: the square
 * of their correlation over b's energy, negative when they are opposed. Each
 * channel counts: their sum would hide a sound that opposes them. */
static double likeness(const int16_t *a, const int16_t *b, unsigned join, unsigned step) {
    double product = 0.0, energy = 1.0; /* silence looks like silence */
    for (unsigned i = 0; i < join; i += step) {
        const double left = b[2u * i], right = b[2u * i + 1u];
        product += a[2u * i] * left + a[2u * i + 1u] * right;
        energy += left * left + right * right;
    }
    return product * (product < 0.0 ? -product : product) / energy;
}

/* The distance from `least` to `most` where the sound at `from + direction *
 * distance` looks the most like the sound at `from`. */
static unsigned best_distance(const int16_t *from, int direction, unsigned least, unsigned most, unsigned join) {
    unsigned best = (least + most) / 2u;
    double score = likeness(from, from + 2 * direction * (int)best, join, COARSE);
    for (unsigned distance = least; distance <= most; distance += COARSE) {
        const double value = likeness(from, from + 2 * direction * (int)distance, join, COARSE);
        if (value > score) { score = value; best = distance; }
    }
    const unsigned first = best > least + COARSE ? best - COARSE + 1u : least;
    const unsigned last = best + COARSE - 1u < most ? best + COARSE - 1u : most;
    score = likeness(from, from + 2 * direction * (int)best, join, 1u);
    for (unsigned distance = first; distance <= last; ++distance) {
        const double value = likeness(from, from + 2 * direction * (int)distance, join, 1u);
        if (value > score) { score = value; best = distance; }
    }
    return best;
}

static void emit_frames(const int16_t *frames, size_t count, raven_stretch_emit emit, void *user) {
    for (size_t i = 0; i < count; ++i) emit(frames[2u * i], frames[2u * i + 1u], user);
}

/* The batch's first join fading into the sound `distance` frames further, or
 * back when negative, then what follows that sound. */
static void emit_joined(raven_stretch *stretch, int distance, raven_stretch_emit emit, void *user) {
    const int16_t *start = batch_start(stretch), *other = start + 2 * distance;
    const unsigned join = stretch->join;
    for (unsigned i = 0; i < 2u * join; ++i) {
        const int weight = (int)(i / 2u) + 1, whole = (int)join + 1;
        stretch->joined[i] = (int16_t)((start[i] * (whole - weight) + other[i] * weight) / whole);
    }
    emit_frames(stretch->joined, join, emit, user);
    emit_frames(other + 2u * join, (size_t)((int)stretch->batch - distance) - join, emit, user);
}

/* The batch was played: it becomes the sound before the next one. */
static void end_batch(raven_stretch *stretch) {
    memmove(stretch->sound, stretch->sound + 2u * stretch->batch,
            2u * RAVEN_STRETCH_MAX_ADDED * sizeof(*stretch->sound));
    stretch->batch = 0;
}

int raven_stretch_flush(raven_stretch *stretch, int change, raven_stretch_emit emit, void *user) {
    int16_t *start = batch_start(stretch);
    const size_t frames = stretch->batch;
    const unsigned join = stretch->join;
    const unsigned wanted = (unsigned)(change < 0 ? -change : change);
    /* Longer goes back into the sound played, shorter jumps within the batch. */
    size_t room = change < 0 ? (frames > join ? frames - join : 0u) : stretch->longest;
    if (room > stretch->longest) room = stretch->longest;
    unsigned least = wanted / 2u, most = wanted + wanted / 2u;
    if (most > room) most = (unsigned)room;
    if (least < join / 2u) least = join / 2u;
    int added = 0;
    if (join && wanted >= join / 2u && frames >= join && least <= most) {
        const int direction = change < 0 ? 1 : -1;
        const int distance = direction * (int)best_distance(start, direction, least, most, join);
        emit_joined(stretch, distance, emit, user);
        added = -distance;
    } else {
        emit_frames(start, frames, emit, user);
    }
    end_batch(stretch);
    return added;
}

unsigned raven_stretch_skim(raven_stretch *stretch, unsigned least, unsigned most,
                            raven_stretch_emit emit, void *user) {
    const unsigned frames = (unsigned)stretch->batch, join = stretch->join;
    unsigned emitted = frames;
    if (least < join) least = join;
    if (most < least) most = least;
    if (join && frames > least) {
        const unsigned distance = best_distance(batch_start(stretch), 1, frames > most ? frames - most : 0u,
                                                frames - least, join);
        emit_joined(stretch, (int)distance, emit, user);
        emitted = frames - distance;
    } else {
        emit_frames(batch_start(stretch), frames, emit, user);
    }
    end_batch(stretch);
    return emitted;
}
