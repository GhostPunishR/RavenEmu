/* The player's picture: the core's frames in every pixel format, half of a
 * linked one's, what leaves the picture as it was, and its copy for a
 * screenshot (RavenEmu, AGPLv3). */
#include "game_picture.h"

#include <libretro.h>
#include <stdio.h>
#include <string.h>

#define CHECK(c) do { if (!(c)) { fprintf(stderr, "%s:%d: %s\n", __FILE__, __LINE__, #c); return 0; } } while (0)

static int shows(const raven_game_picture *picture, unsigned x, unsigned y, int r, int g, int b) {
    const uint8_t *pixel = picture->rgba + ((size_t)y * picture->width + x) * 4u;
    return pixel[0] == r && pixel[1] == g && pixel[2] == b && pixel[3] == 255;
}

static int every_format(void) {
    raven_game_picture picture = {0};
    /* A line longer than the picture: the pitch counts, not the width. */
    const uint16_t rgb565[] = {0xf800, 0x07e0, 0x1234, 0x001f, 0xffff, 0x1234};
    const raven_video_frame packed = {rgb565, 2, 2, 6, RETRO_PIXEL_FORMAT_RGB565};
    raven_game_picture_take(&picture, &packed, 1, 0);
    CHECK(picture.ready && picture.dirty && picture.current && picture.width == 2 && picture.height == 2);
    CHECK(shows(&picture, 0, 0, 255, 0, 0) && shows(&picture, 1, 0, 0, 255, 0));
    CHECK(shows(&picture, 0, 1, 0, 0, 255) && shows(&picture, 1, 1, 255, 255, 255));
    const uint16_t rgb1555[] = {0x7c00, 0x03e0, 0x001f, 0x0421};
    const raven_video_frame old = {rgb1555, 4, 1, 8, RETRO_PIXEL_FORMAT_0RGB1555};
    raven_game_picture_take(&picture, &old, 1, 0);
    CHECK(picture.width == 4 && picture.height == 1);
    CHECK(shows(&picture, 0, 0, 255, 0, 0) && shows(&picture, 1, 0, 0, 255, 0));
    CHECK(shows(&picture, 2, 0, 0, 0, 255) && shows(&picture, 3, 0, 8, 8, 8));
    const uint32_t wide[] = {0x00123456, 0xff789abc};
    const raven_video_frame full = {wide, 1, 2, 4, RETRO_PIXEL_FORMAT_XRGB8888};
    raven_game_picture_take(&picture, &full, 1, 0);
    CHECK(picture.width == 1 && picture.height == 2);
    CHECK(shows(&picture, 0, 0, 0x12, 0x34, 0x56) && shows(&picture, 0, 1, 0x78, 0x9a, 0xbc));
    raven_game_picture_free(&picture);
    CHECK(!picture.rgba && !picture.capacity && !picture.ready && !picture.width);
    return 1;
}

static int linked_games(void) {
    raven_game_picture picture = {0};
    const uint16_t both[] = {0xf800, 0xf800, 0x001f, 0x001f};
    const raven_video_frame frame = {both, 4, 1, 8, RETRO_PIXEL_FORMAT_RGB565};
    raven_game_picture_take(&picture, &frame, 2, 0);
    CHECK(picture.width == 2 && shows(&picture, 0, 0, 255, 0, 0) && shows(&picture, 1, 0, 255, 0, 0));
    raven_game_picture_take(&picture, &frame, 2, 1);
    CHECK(picture.width == 2 && shows(&picture, 0, 0, 0, 0, 255) && shows(&picture, 1, 0, 0, 0, 255));
    raven_game_picture_free(&picture);
    return 1;
}

static int what_is_refused(void) {
    raven_game_picture picture = {0};
    const uint16_t pixels[] = {0xf800, 0x07e0};
    const raven_video_frame good = {pixels, 2, 1, 4, RETRO_PIXEL_FORMAT_RGB565};
    raven_game_picture_take(&picture, &good, 1, 0);
    picture.dirty = 0;
    raven_video_frame frame = good;
    frame.pixels = NULL;  /* the same picture again */
    raven_game_picture_take(&picture, &frame, 1, 0);
    frame = good; frame.width = 0;
    raven_game_picture_take(&picture, &frame, 1, 0);
    frame = good; frame.pitch = 3;  /* shorter than a line */
    raven_game_picture_take(&picture, &frame, 1, 0);
    frame = good; frame.width = frame.height = 4096;
    raven_game_picture_take(&picture, &frame, 1, 0);
    raven_game_picture_take(&picture, NULL, 1, 0);
    CHECK(!picture.dirty && picture.ready && picture.width == 2 && picture.height == 1);
    CHECK(shows(&picture, 0, 0, 255, 0, 0) && shows(&picture, 1, 0, 0, 255, 0));
    /* Another game: nothing to draw until its first frame. */
    raven_game_picture_clear(&picture);
    CHECK(!picture.ready && !picture.current && !picture.width && !picture.height && picture.rgba);
    raven_game_picture_free(&picture);
    return 1;
}

static int screenshots(void) {
    raven_game_picture picture = {0};
    uint32_t argb[7] = {7, 7, 7, 7, 7, 7, 7};
    CHECK(!raven_game_picture_argb(&picture, argb, 7));
    const uint32_t pixels[] = {0x00123456, 0xff789abc, 1, 0x00ff0000, 0x0000ff00, 2};
    const raven_video_frame frame = {pixels, 2, 2, 12, RETRO_PIXEL_FORMAT_XRGB8888};
    raven_game_picture_take(&picture, &frame, 1, 0);
    CHECK(!raven_game_picture_argb(&picture, argb, 3) && !raven_game_picture_argb(&picture, NULL, 4));
    CHECK(argb[0] == 7);
    CHECK(raven_game_picture_argb(&picture, argb, 4));
    CHECK(argb[0] == 0xff123456u && argb[1] == 0xff789abcu && argb[2] == 0xffff0000u && argb[3] == 0xff00ff00u);
    CHECK(argb[4] == 7);
    raven_game_picture_clear(&picture);
    CHECK(!raven_game_picture_argb(&picture, argb, 7));
    raven_game_picture_free(&picture);
    return 1;
}

int main(void) {
    if (!every_format() || !linked_games() || !what_is_refused() || !screenshots()) return 1;
    puts("Game picture: pixel formats, linked games, refused frames and screenshots passed");
    return 0;
}
