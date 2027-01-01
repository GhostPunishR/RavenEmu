/* Fast forward on phones of every speed, in virtual time (RavenEmu, AGPLv3). */
#include <ravenemu/fast_forward.h>
#include <ravenemu/frame_pacer.h>

#include <math.h>
#include <stdio.h>
#include <stdlib.h>

#define CHECK(c) do { if (!(c)) { \
    fprintf(stderr, "%s:%d: %s\n", __FILE__, __LINE__, #c); exit(1); \
} } while (0)

#define GBA_FPS 59.727500569606

typedef struct outcome {
    double speed;    /* against the console */
    double pictures; /* drawn a second */
} outcome;

/* Ten seconds of a game whose frames take `frame_ms` on a display that waits
 * for its next refresh after each draw, itself taking 2 ms. */
static outcome play(double frame_ms, double display_hz, int fast) {
    raven_frame_pacer pacer = {0};
    CHECK(raven_frame_pacer_configure(&pacer, GBA_FPS));
    raven_frame_pacer_set_display(&pacer, display_hz);
    const double refresh = 1e9 / display_hz;
    double now = 0.0;
    unsigned long frames = 0, draws = 0;
    while (now < 10e9) {
        const unsigned due = raven_frame_pacer_tick(&pacer, (uint64_t)now);
        unsigned done = 0;
        while (done < due || (fast && raven_fast_forward_more(due, done, (uint64_t)(done * frame_ms * 1e6), GBA_FPS)))
            ++done;
        CHECK(done <= RAVEN_FRAME_CLOCK_MAX_CATCHUP * RAVEN_FAST_FORWARD_SPEED);
        frames += done;
        ++draws;
        now += done * frame_ms * 1e6 + 2e6;
        now = ceil(now / refresh) * refresh;
    }
    const outcome result = {(double)frames / 10.0 / GBA_FPS, (double)draws / 10.0};
    return result;
}

static void a_light_game_runs_four_times_faster_at_sixty_pictures(void) {
    const outcome normal = play(1.0, 60.0, 0), fast = play(1.0, 60.0, 1);
    CHECK(normal.speed > 0.99 && normal.speed < 1.01 && normal.pictures > 59.0);
    CHECK(fast.speed > 3.96 && fast.speed < 4.04 && fast.pictures > 59.0);
    /* The same on a faster display, which waits between frames. */
    const outcome quick = play(1.0, 120.0, 1);
    CHECK(quick.speed > 3.96 && quick.speed < 4.04 && quick.pictures > 118.0);
}

static void a_heavier_one_gives_what_the_phone_can(void) {
    double before = 4.1;
    for (double cost = 2.0; cost < 12.0; cost += 1.0) {
        const outcome fast = play(cost, 60.0, 1);
        CHECK(fast.speed <= before + 0.01);
        CHECK(fast.pictures > 29.0);  /* never a frozen picture */
        before = fast.speed;
    }
    CHECK(play(4.0, 60.0, 1).speed > 3.0);
    CHECK(play(6.0, 60.0, 1).speed > 2.0);
    CHECK(play(8.0, 60.0, 1).speed > 1.4);
}

/* No gain to be had: the game and its picture stay as they were. */
static void a_game_too_heavy_is_left_alone(void) {
    for (double cost = 11.0; cost < 40.0; cost += 1.0) {
        const outcome normal = play(cost, 60.0, 0), fast = play(cost, 60.0, 1);
        CHECK(fast.speed == normal.speed && fast.pictures == normal.pictures);
    }
}

static void limits(void) {
    CHECK(!raven_fast_forward_more(0, 0, 0, GBA_FPS));  /* nothing due yet: the display is faster */
    CHECK(!raven_fast_forward_more(1, 0, 0, GBA_FPS));
    CHECK(raven_fast_forward_more(1, 1, 0, GBA_FPS));
    CHECK(raven_fast_forward_more(1, 3, 1000, GBA_FPS));
    CHECK(!raven_fast_forward_more(1, 4, 1000, GBA_FPS));
    CHECK(raven_fast_forward_more(3, 11, 1000, GBA_FPS));
    CHECK(!raven_fast_forward_more(3, 12, 1000, GBA_FPS));
    CHECK(!raven_fast_forward_more(1, 1, UINT64_MAX, GBA_FPS));
    CHECK(!raven_fast_forward_more(1, 1, 0, 0.0) && !raven_fast_forward_more(1, 1, 0, NAN));
    CHECK(!raven_fast_forward_more(1, 1, 0, INFINITY));
}

int main(void) {
    a_light_game_runs_four_times_faster_at_sixty_pictures();
    a_heavier_one_gives_what_the_phone_can();
    a_game_too_heavy_is_left_alone();
    limits();
    puts("Fast forward: light, heavy and too heavy games, and limits passed");
    return 0;
}
