#ifndef RAVEN_NATIVE_INPUT_H
#define RAVEN_NATIVE_INPUT_H

#include <stdatomic.h>
#include <stdint.h>

/* Low 16 bits: held Libretro joypad buttons. High 16 bits: rising edges
 * waiting for a frame. Packing both keeps set/clear/frame capture atomic.
 * The touch screen (Libretro's pointer) packs the same way: bits 0-15 and
 * 16-31 the position, offset by 0x8000, bit 32 a finger down, bit 33 a
 * touch waiting for a frame. The two sticks pack as four signed 16-bit axes,
 * the left one's first. */
typedef struct raven_input {
    _Atomic uint32_t live;
    uint16_t frame; /* Only the emulation owner reads/writes this snapshot. */
    _Atomic uint64_t touch;
    int16_t touch_x, touch_y; /* The owner's snapshot, as frame. */
    uint8_t touching;
    _Atomic uint64_t sticks;
    int16_t stick_axes[4]; /* The owner's snapshot: left x, y, right x, y. */
} raven_input;

/* A plain initializer: ATOMIC_VAR_INIT is obsolete since C17 and gone in C23,
 * the default of GCC 15. */
#define RAVEN_INPUT_INITIALIZER { 0, 0, 0, 0, 0, 0, 0, {0} }

/* UI/controller producers may call these while the emulation owner runs.
 * A release keeps a quick press pending; clear explicitly discards it,
 * the touch screen's too, and centres the sticks. */
void raven_input_set_buttons(raven_input *input, unsigned buttons);
void raven_input_clear_buttons(raven_input *input);

/* A finger on the touch screen, or moving on it, at a fraction of the
 * picture from its left and top edges (0 to 1; beyond, the nearest edge).
 * A touch lifted before the next frame still reaches it. */
void raven_input_touch(raven_input *input, float x, float y);
void raven_input_release_touch(raven_input *input);

/* Both sticks where they are held: -1 to 1 from left to right and from top to
 * bottom (beyond, the nearest edge; NaN, the centre). Kept until they move. */
void raven_input_set_sticks(raven_input *input, float left_x, float left_y, float right_x, float right_y);

/* Owner only: capture held buttons and consume pending presses immediately
 * before retro_run. Every input callback then sees the same frame snapshot. */
uint16_t raven_input_begin_frame(raven_input *input);
int16_t raven_input_pressed(const raven_input *input, unsigned id);
/* RETRO_DEVICE_POINTER's X and Y, -0x7fff to 0x7fff across the picture,
 * PRESSED and COUNT, from the frame's snapshot. */
int16_t raven_input_pointer(const raven_input *input, unsigned id);
/* RETRO_DEVICE_ANALOG's left (index 0) and right (1) sticks, X and Y from
 * -0x7fff to 0x7fff, from the frame's snapshot. */
int16_t raven_input_analog(const raven_input *input, unsigned index, unsigned id);

#endif
