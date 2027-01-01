#ifndef RAVENEMU_FRAME_PACER_H
#define RAVENEMU_FRAME_PACER_H

#include <ravenemu/frame_clock.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/* RavenEmu display-locked pacing (project AGPLv3), the idea of RetroArch's
 * "vsync + dynamic rate control" written for RavenEmu, as the beta's
 * DisplayCadence and GbFramePacer do. Call only on the emulation owner
 * thread, once per presented picture. Pure: no sleep, no core access.
 *
 * A timer at the console's rate never falls on the display: at 59.73 FPS on
 * a 60 Hz screen one picture stays up twice about every 3.7 s. When the
 * display refreshes at n times the core rate, within RAVEN_FRAME_PACER_MAX_SKEW,
 * one core frame runs every n refreshes instead, and the game runs that much
 * faster or slower (0.46 % at 60 Hz); raven_frame_pacer_speed() tells the
 * audio. The rate the system reports is only trusted once the measured
 * intervals between calls agree with it: until then, and on any display that
 * does not divide the core rate (90 Hz), the monotonic frame clock paces at
 * the console's own rate. */
#define RAVEN_FRAME_PACER_MAX_SKEW 0.05
#define RAVEN_FRAME_PACER_MAX_VSYNCS 4u
/* Agreeing intervals needed to lock, and disagreeing ones that unlock. */
#define RAVEN_FRAME_PACER_LOCK_DRAWS 30u
#define RAVEN_FRAME_PACER_UNLOCK_DRAWS 8u
/* Catching up (raven_frame_pacer_more), in console frames: what one draw may
 * run without costing a picture, and the wait that says the display, not the
 * phone, holds the game back. */
#define RAVEN_FRAME_PACER_FREE 0.9
#define RAVEN_FRAME_PACER_WAITED 0.25

typedef struct raven_frame_pacer {
    raven_frame_clock clock;    /* At the core rate, kept running when locked. */
    double core_fps;
    double display_hz;
    uint64_t vsync_ns;          /* Display period; 0 when unknown. */
    unsigned vsyncs_per_frame;  /* 0 when the display does not divide the core rate. */
    unsigned pending;           /* Refreshes counted towards the next frame. */
    unsigned agreeing;          /* Consecutive intervals of whole refreshes. */
    unsigned disagreeing;       /* Consecutive other intervals, once locked. */
    double average_ns;          /* Measured refresh, averaged over agreeing draws. */
    uint64_t previous_ns;
    int started;
    int locked;
    uint64_t tick_ns;           /* The previous tick, 0 before the first. */
    uint64_t spent_ns;          /* Spent in frames by the draw after it. */
    uint64_t waited_ns;         /* And the rest of the time until this tick. */
    double frame_ns;            /* A frame's cost, averaged over about sixteen. */
    unsigned owed;              /* Due frames left for a later draw. */
    int caught_up;              /* The last draw gave up a picture to catch up. */
} raven_frame_pacer;

/* Refreshes per core frame, 1..RAVEN_FRAME_PACER_MAX_VSYNCS, or 0 when the
 * display rate is not a multiple of the core rate within the skew. */
unsigned raven_frame_cadence(double display_hz, double core_fps);

/* As raven_frame_clock_configure; the display stays unknown until set. */
int raven_frame_pacer_configure(raven_frame_pacer *pacer, double core_fps);
/* The refresh rate the system reports; 0 or nonsense means unknown. A new
 * rate unlocks until the measured intervals agree with it again. */
void raven_frame_pacer_set_display(raven_frame_pacer *pacer, double display_hz);
/* After a pause, a surface change or a restored state. */
void raven_frame_pacer_reset(raven_frame_pacer *pacer);
/* Core frames due now, those left behind included, 0..RAVEN_FRAME_CLOCK_MAX_CATCHUP. */
unsigned raven_frame_pacer_tick(raven_frame_pacer *pacer, uint64_t now_ns);

/* A draw that runs several heavy frames to catch up ends late itself, and
 * the next one owes as many again: a phone 10 % too slow, when a notification
 * takes some of its time for one, would show 20 pictures a second where it can
 * show 50. So a draw runs its `due` frames one by one, and asks before each
 * whether to go on: `done` were run, in `spent_ns`. Beyond the first, one more
 * runs when it
 * - still fits in the frame's time: no picture is lost;
 * - or the display made the last draw wait: that time is free;
 * - or, one draw in two and once, when the phone is fast enough to catch up. */
int raven_frame_pacer_more(const raven_frame_pacer *pacer, unsigned due, unsigned done, uint64_t spent_ns);
/* After the draw's last frame, none included: those left are owed. */
void raven_frame_pacer_ran(raven_frame_pacer *pacer, unsigned due, unsigned done, uint64_t spent_ns);
int raven_frame_pacer_locked(const raven_frame_pacer *pacer);
/* The game's speed against the console: 1.0, or the display's when locked. */
double raven_frame_pacer_speed(const raven_frame_pacer *pacer);

/* Preemptive frames rerun up to three frames within one: a phone too slow
 * for that misses refreshes at every press. A frame that replayed and took
 * more than RAVEN_REPLAY_BUDGET of the core's frame period overran; at
 * RAVEN_REPLAY_OVERRUNS overruns within RAVEN_REPLAY_WINDOW replays, the
 * guard says to replay one frame less. Pure, emulation owner only. */
#define RAVEN_REPLAY_BUDGET 0.75
#define RAVEN_REPLAY_WINDOW 8u
#define RAVEN_REPLAY_OVERRUNS 3u

typedef struct raven_replay_guard {
    unsigned replays;
    unsigned overruns;
} raven_replay_guard;

/* After each frame that replayed, with its whole cost: 1 when the frames
 * should be lowered (the count then starts again), else 0. */
int raven_replay_guard_overloaded(raven_replay_guard *guard, uint64_t cost_ns, double core_fps);

#ifdef __cplusplus
}
#endif

#endif
