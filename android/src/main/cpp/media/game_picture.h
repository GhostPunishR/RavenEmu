#ifndef RAVEN_GAME_PICTURE_H
#define RAVEN_GAME_PICTURE_H

#include <ravenemu/frontend.h>
#include <stddef.h>
#include <stdint.h>

/* The game's latest picture, in the colours the renderer draws: tightly
 * packed, top-first RGBA. Emulation (GL) thread only. Zeroed, it is empty. */
typedef struct raven_game_picture {
    uint8_t *rgba;
    size_t capacity;        /* bytes of `rgba` */
    unsigned width, height; /* 0 without a picture */
    int dirty;              /* new pixels since the renderer last drew */
    int ready;              /* there is a picture to draw */
    int current;            /* it is of the game as it stands, not of before a loaded state */
} raven_game_picture;

/* The core's frame, whatever its pixel format; of linked games, which come
 * side by side, only the half of `player`. A frame without pixels (the same
 * one again), too large or malformed leaves the picture as it was. */
void raven_game_picture_take(raven_game_picture *picture, const raven_video_frame *frame,
                             unsigned players, unsigned player);
/* Nothing to draw any more; the memory stays for the next game. */
void raven_game_picture_clear(raven_game_picture *picture);
void raven_game_picture_free(raven_game_picture *picture);

#endif
