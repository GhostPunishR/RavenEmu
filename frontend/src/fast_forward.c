#include <ravenemu/fast_forward.h>

#include <math.h>

int raven_fast_forward_more(unsigned due, unsigned done, uint64_t spent_ns, double core_fps) {
    if (!due || !done || !(core_fps > 0.0) || !isfinite(core_fps)) return 0;
    if (done >= due * RAVEN_FAST_FORWARD_SPEED) return 0;
    const double spent = (double)spent_ns, average = spent / done;
    const double budget = RAVEN_FAST_FORWARD_BUDGET * 1e9 / core_fps;
    return 3.0 * average <= budget && spent + average <= budget;
}
