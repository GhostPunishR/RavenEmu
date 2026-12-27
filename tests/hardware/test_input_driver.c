#include "input_driver.h"
#include <libretro.h>
#include <math.h>
#include <stdint.h>
#include <stdio.h>

#define BUTTON(id) (1u << (id))
#define CHECK(condition) do { \
    if (!(condition)) { \
        fprintf(stderr, "%s:%d: %s\n", __FILE__, __LINE__, #condition); \
        return 0; \
    } \
} while (0)

static int initial_and_invalid_buttons(void) {
    raven_input input = RAVEN_INPUT_INITIALIZER;
    CHECK(raven_input_begin_frame(&input) == 0);
    for (unsigned id = 0; id < 16; ++id) CHECK(!raven_input_pressed(&input, id));
    CHECK(!raven_input_pressed(&input, 16));
    CHECK(!raven_input_pressed(&input, 256));
    raven_input_set_buttons(&input, 0xffff0000u);
    CHECK(raven_input_begin_frame(&input) == 0);
    return 1;
}

static int brief_press_lasts_one_frame(void) {
    raven_input input = RAVEN_INPUT_INITIALIZER;
    raven_input_set_buttons(&input, BUTTON(RETRO_DEVICE_ID_JOYPAD_A));
    raven_input_set_buttons(&input, 0);
    /* Neither a release nor extra screen refreshes consume the pending tap. */
    CHECK(!raven_input_pressed(&input, RETRO_DEVICE_ID_JOYPAD_A));
    CHECK(raven_input_begin_frame(&input) == BUTTON(RETRO_DEVICE_ID_JOYPAD_A));
    CHECK(raven_input_pressed(&input, RETRO_DEVICE_ID_JOYPAD_A));
    CHECK(raven_input_begin_frame(&input) == 0);
    return 1;
}

static int held_then_released(void) {
    raven_input input = RAVEN_INPUT_INITIALIZER;
    raven_input_set_buttons(&input, BUTTON(RETRO_DEVICE_ID_JOYPAD_B));
    for (int frame = 0; frame < 4; ++frame) {
        CHECK(raven_input_begin_frame(&input) == BUTTON(RETRO_DEVICE_ID_JOYPAD_B));
        /* Repeating the held mask must not queue another press. */
        raven_input_set_buttons(&input, BUTTON(RETRO_DEVICE_ID_JOYPAD_B));
    }
    raven_input_set_buttons(&input, 0);
    CHECK(raven_input_begin_frame(&input) == 0);
    return 1;
}

static int callbacks_share_one_snapshot(void) {
    raven_input input = RAVEN_INPUT_INITIALIZER;
    raven_input_set_buttons(&input, BUTTON(RETRO_DEVICE_ID_JOYPAD_A));
    raven_input_begin_frame(&input);
    raven_input_set_buttons(&input, BUTTON(RETRO_DEVICE_ID_JOYPAD_B));
    CHECK(raven_input_pressed(&input, RETRO_DEVICE_ID_JOYPAD_A));
    CHECK(!raven_input_pressed(&input, RETRO_DEVICE_ID_JOYPAD_B));
    CHECK(raven_input_begin_frame(&input) == BUTTON(RETRO_DEVICE_ID_JOYPAD_B));
    raven_input_clear_buttons(&input);
    /* A concurrent lifecycle clear takes effect at the next frame boundary. */
    CHECK(raven_input_pressed(&input, RETRO_DEVICE_ID_JOYPAD_B));
    CHECK(raven_input_begin_frame(&input) == 0);
    return 1;
}

static int combinations_keep_each_press(void) {
    raven_input input = RAVEN_INPUT_INITIALIZER;
    unsigned diagonal = BUTTON(RETRO_DEVICE_ID_JOYPAD_UP) | BUTTON(RETRO_DEVICE_ID_JOYPAD_RIGHT);
    raven_input_set_buttons(&input, diagonal);
    raven_input_set_buttons(&input, diagonal | BUTTON(RETRO_DEVICE_ID_JOYPAD_A));
    raven_input_set_buttons(&input, BUTTON(RETRO_DEVICE_ID_JOYPAD_A));
    CHECK(raven_input_begin_frame(&input) == (diagonal | BUTTON(RETRO_DEVICE_ID_JOYPAD_A)));
    CHECK(raven_input_begin_frame(&input) == BUTTON(RETRO_DEVICE_ID_JOYPAD_A));
    raven_input_set_buttons(&input, 0);
    CHECK(raven_input_begin_frame(&input) == 0);
    return 1;
}

static int clear_discards_held_and_pending(void) {
    raven_input input = RAVEN_INPUT_INITIALIZER;
    raven_input_set_buttons(&input, BUTTON(RETRO_DEVICE_ID_JOYPAD_START));
    raven_input_set_buttons(&input, 0);
    raven_input_set_buttons(&input, BUTTON(RETRO_DEVICE_ID_JOYPAD_SELECT));
    raven_input_clear_buttons(&input);
    CHECK(raven_input_begin_frame(&input) == 0);
    CHECK(raven_input_begin_frame(&input) == 0);
    /* A fresh press after resuming is still accepted. */
    raven_input_set_buttons(&input, BUTTON(RETRO_DEVICE_ID_JOYPAD_SELECT));
    CHECK(raven_input_begin_frame(&input) == BUTTON(RETRO_DEVICE_ID_JOYPAD_SELECT));
    return 1;
}

static int gba_shoulders_use_libretro_slots(void) {
    _Static_assert(RETRO_DEVICE_ID_JOYPAD_L == 10, "Libretro L slot changed");
    _Static_assert(RETRO_DEVICE_ID_JOYPAD_R == 11, "Libretro R slot changed");
    raven_input input = RAVEN_INPUT_INITIALIZER;
    raven_input_set_buttons(&input, BUTTON(10));
    raven_input_set_buttons(&input, BUTTON(10) | BUTTON(11));
    raven_input_set_buttons(&input, 0);
    CHECK(raven_input_begin_frame(&input) == (BUTTON(10) | BUTTON(11)));
    CHECK(raven_input_pressed(&input, RETRO_DEVICE_ID_JOYPAD_L));
    CHECK(raven_input_pressed(&input, RETRO_DEVICE_ID_JOYPAD_R));
    CHECK(!raven_input_pressed(&input, RETRO_DEVICE_ID_JOYPAD_X));
    CHECK(!raven_input_pressed(&input, RETRO_DEVICE_ID_JOYPAD_Y));
    CHECK(raven_input_begin_frame(&input) == 0);
    return 1;
}

/* The pixel a core finds for a pointer axis, as RavenCore's DS core does. */
static int pixel(int16_t axis, int size) { return ((axis + 0x8000) * size) >> 16; }

static int touch_maps_the_picture(void) {
    raven_input input = RAVEN_INPUT_INITIALIZER;
    raven_input_begin_frame(&input);
    CHECK(!raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_PRESSED));
    /* The bottom screen of the stacked layout: rows 192 to 383 of 384. */
    raven_input_touch(&input, 0.0f, 0.5f);
    raven_input_begin_frame(&input);
    CHECK(raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_PRESSED) == 1);
    CHECK(raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_COUNT) == 1);
    CHECK(pixel(raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_X), 256) == 0);
    CHECK(pixel(raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_Y), 384) == 192);
    raven_input_touch(&input, 0.99999f, 1.0f);
    raven_input_begin_frame(&input);
    CHECK(pixel(raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_X), 256) == 255);
    CHECK(pixel(raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_Y), 384) == 383);
    /* Every value stays in Libretro's range, beyond the edges and for NaN. */
    const float outside[] = {-3.0f, 7.0f, NAN, 1e-9f};
    for (unsigned i = 0; i < sizeof(outside) / sizeof(outside[0]); ++i) {
        raven_input_touch(&input, outside[i], outside[i]);
        raven_input_begin_frame(&input);
        const int16_t x = raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_X);
        CHECK(x != INT16_MIN && pixel(x, 256) >= 0 && pixel(x, 256) <= 255);
    }
    CHECK(raven_input_pointer(&input, 7) == 0);
    return 1;
}

static int quick_tap_lasts_one_frame(void) {
    raven_input input = RAVEN_INPUT_INITIALIZER;
    raven_input_touch(&input, 0.25f, 0.75f);
    raven_input_release_touch(&input);
    raven_input_begin_frame(&input);
    CHECK(raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_PRESSED) == 1);
    CHECK(pixel(raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_X), 256) == 64);
    raven_input_begin_frame(&input);
    CHECK(!raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_PRESSED));
    /* Held, then lifted: pressed until the frame after the release. */
    raven_input_touch(&input, 0.5f, 0.5f);
    raven_input_begin_frame(&input);
    raven_input_begin_frame(&input);
    CHECK(raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_PRESSED) == 1);
    raven_input_release_touch(&input);
    raven_input_begin_frame(&input);
    CHECK(!raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_PRESSED));
    /* Clear lets go of the screen with the buttons, pending tap included. */
    raven_input_touch(&input, 0.5f, 0.5f);
    raven_input_release_touch(&input);
    raven_input_clear_buttons(&input);
    raven_input_begin_frame(&input);
    CHECK(!raven_input_pointer(&input, RETRO_DEVICE_ID_POINTER_PRESSED));
    return 1;
}

static int sticks_keep_their_place(void) {
    raven_input input = RAVEN_INPUT_INITIALIZER;
    raven_input_set_sticks(&input, 0.5f, -1.0f, -0.25f, 1.0f);
    CHECK(raven_input_analog(&input, 0, 0) == 0);  /* the frame's snapshot, not the live stick */
    for (int frame = 0; frame < 2; ++frame) {
        raven_input_begin_frame(&input);
        CHECK(raven_input_analog(&input, RETRO_DEVICE_INDEX_ANALOG_LEFT, RETRO_DEVICE_ID_ANALOG_X) == 16383);
        CHECK(raven_input_analog(&input, RETRO_DEVICE_INDEX_ANALOG_LEFT, RETRO_DEVICE_ID_ANALOG_Y) == -0x7fff);
        CHECK(raven_input_analog(&input, RETRO_DEVICE_INDEX_ANALOG_RIGHT, RETRO_DEVICE_ID_ANALOG_X) == -8191);
        CHECK(raven_input_analog(&input, RETRO_DEVICE_INDEX_ANALOG_RIGHT, RETRO_DEVICE_ID_ANALOG_Y) == 0x7fff);
        CHECK(raven_input_analog(&input, RETRO_DEVICE_INDEX_ANALOG_BUTTON, 0) == 0);
        CHECK(raven_input_analog(&input, 0, 2) == 0);
    }
    /* Beyond the edges, the edge; no number, the centre. */
    raven_input_set_sticks(&input, -7.0f, 3.0f, NAN, INFINITY);
    raven_input_begin_frame(&input);
    CHECK(raven_input_analog(&input, 0, 0) == -0x7fff && raven_input_analog(&input, 0, 1) == 0x7fff);
    CHECK(raven_input_analog(&input, 1, 0) == 0 && raven_input_analog(&input, 1, 1) == 0x7fff);
    raven_input_clear_buttons(&input);
    raven_input_begin_frame(&input);
    for (unsigned axis = 0; axis < 4; ++axis) CHECK(raven_input_analog(&input, axis / 2, axis % 2) == 0);
    return 1;
}

int main(void) {
    if (!initial_and_invalid_buttons() || !brief_press_lasts_one_frame() ||
        !held_then_released() || !callbacks_share_one_snapshot() ||
        !combinations_keep_each_press() || !clear_discards_held_and_pending() ||
        !gba_shoulders_use_libretro_slots() || !touch_maps_the_picture() ||
        !quick_tap_lasts_one_frame() || !sticks_keep_their_place()) return 1;
    puts("Native joypad, touch screen and sticks: 10 input scenarios passed");
    return 0;
}
