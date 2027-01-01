#include "game_picture.h"

#include <libretro.h>
#include <stdlib.h>
#include <string.h>

#define MAX_FRAME_SIZE (2048u * 2048u)

static uint8_t stretch5(uint32_t value) {
    return (uint8_t)((value << 3u) | (value >> 2u));
}
static uint8_t stretch6(uint32_t value) {
    return (uint8_t)((value << 2u) | (value >> 4u));
}

static void convert_line(const uint8_t *line, int format, unsigned width, uint8_t *dest) {
    for (unsigned x = 0; x < width; ++x, dest += 4) {
        uint8_t r, g, b;
        if (format == RETRO_PIXEL_FORMAT_XRGB8888) {
            uint32_t px;
            memcpy(&px, line + x * 4u, 4);
            r = (uint8_t)(px >> 16u);
            g = (uint8_t)(px >> 8u);
            b = (uint8_t)px;
        } else {
            uint16_t px;
            memcpy(&px, line + x * 2u, 2);
            if (format == RETRO_PIXEL_FORMAT_RGB565) {
                r = stretch5((px >> 11u) & 31u);
                g = stretch6((px >> 5u) & 63u);
                b = stretch5(px & 31u);
            } else {
                r = stretch5((px >> 10u) & 31u);
                g = stretch5((px >> 5u) & 31u);
                b = stretch5(px & 31u);
            }
        }
        dest[0] = r; dest[1] = g; dest[2] = b; dest[3] = 255;
    }
}

void raven_game_picture_take(raven_game_picture *picture, const raven_video_frame *frame,
                             unsigned players, unsigned player) {
    if (!frame || !frame->pixels) return;  /* Libretro frame duplication. */
    unsigned w = frame->width, h = frame->height;
    unsigned first = 0;
    if (players == 2) {
        w /= 2;
        first = player ? w : 0;
    }
    if (!w || !h || (size_t)w * h > MAX_FRAME_SIZE) return;
    const size_t required = (size_t)w * h * 4;
    if (required > picture->capacity) {
        uint8_t *expanded = (uint8_t *)realloc(picture->rgba, required);
        if (!expanded) return;
        picture->rgba = expanded;
        picture->capacity = required;
    }
    const unsigned bytes_per_pixel = frame->pixel_format == RETRO_PIXEL_FORMAT_XRGB8888 ? 4 : 2;
    if (frame->pitch < (size_t)(first + w) * bytes_per_pixel) return;
    for (unsigned y = 0; y < h; ++y)
        convert_line((const uint8_t *)frame->pixels + y * frame->pitch + (size_t)first * bytes_per_pixel,
                     (int)frame->pixel_format, w, picture->rgba + (size_t)y * w * 4);
    picture->width = w;
    picture->height = h;
    picture->ready = picture->dirty = picture->current = 1;
}

int raven_game_picture_argb(const raven_game_picture *picture, uint32_t *argb, size_t capacity) {
    const size_t count = (size_t)picture->width * picture->height;
    if (!picture->ready || !count || count > capacity || !argb) return 0;
    const uint8_t *pixel = picture->rgba;
    for (size_t i = 0; i < count; ++i, pixel += 4)
        argb[i] = UINT32_C(0xff000000) | (uint32_t)pixel[0] << 16u | (uint32_t)pixel[1] << 8u | pixel[2];
    return 1;
}

void raven_game_picture_clear(raven_game_picture *picture) {
    picture->ready = picture->dirty = picture->current = 0;
    picture->width = picture->height = 0;
}

void raven_game_picture_free(raven_game_picture *picture) {
    raven_game_picture_clear(picture);
    free(picture->rgba);
    picture->rgba = NULL;
    picture->capacity = 0;
}
