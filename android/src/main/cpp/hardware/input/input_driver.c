#include "input_driver.h"

#include <libretro.h>

#define BUTTON_MASK UINT32_C(0xffff)
#define PENDING_SHIFT 16u
#define TOUCH_DOWN (UINT64_C(1) << 32)
#define TOUCH_PENDING (UINT64_C(1) << 33)

void raven_input_set_buttons(raven_input *input, unsigned buttons) {
    const uint32_t held = (uint32_t)buttons & BUTTON_MASK;
    uint32_t previous = atomic_load_explicit(&input->live, memory_order_relaxed);
    uint32_t next;
    do {
        const uint32_t pressed = held & ~(previous & BUTTON_MASK);
        const uint32_t pending = (previous >> PENDING_SHIFT) | pressed;
        next = held | (pending << PENDING_SHIFT);
    } while (!atomic_compare_exchange_weak_explicit(
        &input->live, &previous, next, memory_order_relaxed, memory_order_relaxed));
}

void raven_input_clear_buttons(raven_input *input) {
    /* Do not mutate the owner's snapshot from the UI during a running frame. */
    atomic_store_explicit(&input->live, 0, memory_order_relaxed);
    atomic_store_explicit(&input->touch, 0, memory_order_relaxed);
    atomic_store_explicit(&input->sticks, 0, memory_order_relaxed);
}

/* Libretro's pointer axis, offset by 0x8000: the core's pixel is then
 * (value * size) >> 16, from 0 to size - 1. NaN goes to the first edge. */
static uint64_t touch_axis(float fraction) {
    if (!(fraction > 0.0f)) return 1;
    if (fraction >= 1.0f) return 0xffff;
    const uint64_t value = (uint64_t)(fraction * 65536.0f);
    return value ? value : 1;
}

void raven_input_touch(raven_input *input, float x, float y) {
    atomic_store_explicit(&input->touch,
        touch_axis(x) | (touch_axis(y) << 16) | TOUCH_DOWN | TOUCH_PENDING, memory_order_relaxed);
}

void raven_input_release_touch(raven_input *input) {
    atomic_fetch_and_explicit(&input->touch, ~TOUCH_DOWN, memory_order_relaxed);
}

static uint64_t stick_axis(float value) {
    if (!(value > -1.0f)) value = value <= -1.0f ? -1.0f : 0.0f;  /* NaN: centred. */
    if (value > 1.0f) value = 1.0f;
    return (uint16_t)(int16_t)(value * 32767.0f);
}

void raven_input_set_sticks(raven_input *input, float left_x, float left_y, float right_x, float right_y) {
    atomic_store_explicit(&input->sticks, stick_axis(left_x) | (stick_axis(left_y) << 16) |
        (stick_axis(right_x) << 32) | (stick_axis(right_y) << 48), memory_order_relaxed);
}

uint16_t raven_input_begin_frame(raven_input *input) {
    uint32_t previous = atomic_load_explicit(&input->live, memory_order_relaxed);
    while (!atomic_compare_exchange_weak_explicit(
        &input->live, &previous, previous & BUTTON_MASK,
        memory_order_relaxed, memory_order_relaxed)) {}
    input->frame = (uint16_t)((previous & BUTTON_MASK) | (previous >> PENDING_SHIFT));
    const uint64_t touch = atomic_fetch_and_explicit(&input->touch, ~TOUCH_PENDING, memory_order_relaxed);
    input->touching = (touch & (TOUCH_DOWN | TOUCH_PENDING)) != 0;
    input->touch_x = input->touching ? (int16_t)((int32_t)(touch & 0xffff) - 0x8000) : 0;
    input->touch_y = input->touching ? (int16_t)((int32_t)((touch >> 16) & 0xffff) - 0x8000) : 0;
    const uint64_t sticks = atomic_load_explicit(&input->sticks, memory_order_relaxed);
    for (unsigned axis = 0; axis < 4; ++axis) input->stick_axes[axis] = (int16_t)(uint16_t)(sticks >> (16 * axis));
    return input->frame;
}

int16_t raven_input_pressed(const raven_input *input, unsigned id) {
    return id < 16u && (input->frame & (UINT32_C(1) << id)) ? 1 : 0;
}

int16_t raven_input_pointer(const raven_input *input, unsigned id) {
    switch (id) {
    case RETRO_DEVICE_ID_POINTER_X: return input->touch_x;
    case RETRO_DEVICE_ID_POINTER_Y: return input->touch_y;
    case RETRO_DEVICE_ID_POINTER_PRESSED:
    case RETRO_DEVICE_ID_POINTER_COUNT: return input->touching;
    default: return 0;
    }
}

int16_t raven_input_analog(const raven_input *input, unsigned index, unsigned id) {
    return index <= RETRO_DEVICE_INDEX_ANALOG_RIGHT && id <= RETRO_DEVICE_ID_ANALOG_Y
        ? input->stick_axes[2 * index + id] : 0;
}
