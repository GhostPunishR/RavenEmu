#ifndef RAVEN_NATIVE_INPUT_H
#define RAVEN_NATIVE_INPUT_H

#include <stdatomic.h>
#include <stdint.h>

/* Low 16 bits: held Libretro joypad buttons. High 16 bits: rising edges
 * waiting for a frame. Packing both keeps set/clear/frame capture atomic.
 * The touch screen (Libretro's pointer) packs the same way: bits 0-15 and
 * 16-31 the position, offset by 0x8000, bit 32 a finger down, bit 33 a
 * touch waiting for a frame. */
typedef struct raven_input {
    _Atomic uint32_t live;
    uint16_t frame; /* Only the emulation owner reads/writes this snapshot. */
    _Atomic uint64_t touch;
    int16_t touch_x, touch_y; /* The owner's snapshot, as frame. */
    uint8_t touching;
} raven_input;

/* A plain initializer: ATOMIC_VAR_INIT is obsolete since C17 and gone in C23,
 * the default of GCC 15. */
#define RAVEN_INPUT_INITIALIZER { 0, 0, 0, 0, 0, 0 }

/* UI/controller producers may call these while the emulation owner runs.
 * A release keeps a quick press pending; clear explicitly discards it,
 * the touch screen's too. */
void raven_input_set_buttons(raven_input *input, unsigned buttons);
void raven_input_clear_buttons(raven_input *input);

/* A finger on the touch screen, or moving on it, at a fraction of the
 * picture from its left and top edges (0 to 1; beyond, the nearest edge).
 * A touch lifted before the next frame still reaches it. */
void raven_input_touch(raven_input *input, float x, float y);
void raven_input_release_touch(raven_input *input);

/* Owner only: capture held buttons and consume pending presses immediately
 * before retro_run. Every input callback then sees the same frame snapshot. */
uint16_t raven_input_begin_frame(raven_input *input);
int16_t raven_input_pressed(const raven_input *input, unsigned id);
/* RETRO_DEVICE_POINTER's X and Y, -0x7fff to 0x7fff across the picture,
 * PRESSED and COUNT, from the frame's snapshot. */
int16_t raven_input_pointer(const raven_input *input, unsigned id);

#endif
