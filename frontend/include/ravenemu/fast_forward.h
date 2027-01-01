#ifndef RAVENEMU_FAST_FORWARD_H
#define RAVENEMU_FAST_FORWARD_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/* Fast forward (project AGPLv3): how many frames one drawn picture stands
 * for. Up to RAVEN_FAST_FORWARD_SPEED times those the pacer asks for, as in the
 * beta, within a time the phone can spend without freezing the picture: under
 * two console frames, so that 30 pictures a second still show, or 60 when the
 * frames are light. Pure, emulation owner only. */
#define RAVEN_FAST_FORWARD_SPEED 4u
#define RAVEN_FAST_FORWARD_BUDGET 1.8

/* Whether to run one more frame in this draw, beyond the `due` ones of the
 * normal speed: `done` were run, in `spent_ns`. The next one is taken to last
 * as long as they did on average, and must end within the budget; the budget
 * must also hold three such frames, or the picture would come half as often
 * for a game no faster. */
int raven_fast_forward_more(unsigned due, unsigned done, uint64_t spent_ns, double core_fps);

#ifdef __cplusplus
}
#endif

#endif
