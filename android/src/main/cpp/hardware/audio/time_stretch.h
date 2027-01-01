#ifndef RAVEN_NATIVE_TIME_STRETCH_H
#define RAVEN_NATIVE_TIME_STRETCH_H

#include <stddef.h>
#include <stdint.h>

/* Longer or shorter PCM16 stereo at the same pitch (RavenEmu code, AGPLv3):
 * the classic overlap-add method. A stretch of sound is played twice, or
 * skipped, where the waveform looks most like itself, and the join is
 * cross-faded. For a game that runs late for a moment: the sound lasts a
 * little longer instead of stopping. Pure: no device, no allocation. */

/* The longest batch taken at once, and the longest sound added to it. */
#define RAVEN_STRETCH_MAX_BATCH 16384u
#define RAVEN_STRETCH_MAX_ADDED 4096u

typedef struct raven_stretch {
    unsigned join;       /* frames of a cross-fade, 8 ms */
    unsigned longest;    /* the most added or removed at once, 40 ms */
    /* The sound already played, then the batch. */
    int16_t sound[2 * (RAVEN_STRETCH_MAX_ADDED + RAVEN_STRETCH_MAX_BATCH)];
    int16_t joined[2 * RAVEN_STRETCH_MAX_ADDED];
    size_t batch;        /* frames of the batch */
} raven_stretch;

typedef void (*raven_stretch_emit)(int16_t left, int16_t right, void *user);

/* Forgets the sound played, for a stream at `rate` frames a second. */
void raven_stretch_reset(raven_stretch *stretch, double rate);
/* Adds a frame to the batch; 0 once it is full. */
int raven_stretch_push(raven_stretch *stretch, int16_t left, int16_t right);
/* Emits the batch, about `change` frames longer, or shorter when negative:
 * between half and one and a half times that, where the join is the least
 * heard. A change too small for a join, or a batch too short, leaves it as it
 * is. Returns the frames really added, negative when removed. */
int raven_stretch_flush(raven_stretch *stretch, int change, raven_stretch_emit emit, void *user);
/* Fast forward: emits only `least` to `most` frames of the batch, and never
 * less than a join, from its beginning joined to its end where the join is the
 * least heard; the whole batch when it is no longer than `least`. What follows
 * joins on. Returns the frames emitted. */
unsigned raven_stretch_skim(raven_stretch *stretch, unsigned least, unsigned most,
                            raven_stretch_emit emit, void *user);

#endif
