/* RavenCore's Nintendo DS core through the frontend: a game read from a file,
 * both screens in one picture, the touch screen asked for on port 0, the
 * layout option, an instant state and the save chip. The game is made here:
 * a header with its checksum and two processors that wait in a loop. */
#include <ravenemu/frontend.h>
#include <libretro.h>

#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#define CHECK(condition) do { if (!(condition)) { \
    fprintf(stderr, "%s:%d: CHECK failed: %s\n", __FILE__, __LINE__, #condition); \
    exit(1); } } while (0)

/* The limit the Android bridge puts on an instant state. */
#define MAX_STATE_BYTES (16u * 1024u * 1024u)

struct observations {
    unsigned frames, width, height, pixel_format;
    size_t pitch, samples;
    int touch_asked;
};

static void video(const raven_video_frame *frame, void *opaque) {
    struct observations *seen = opaque;
    if (!frame->pixels) return;
    seen->frames++;
    seen->width = frame->width;
    seen->height = frame->height;
    seen->pitch = frame->pitch;
    seen->pixel_format = frame->pixel_format;
}

static void audio(const int16_t *samples, size_t frames, void *opaque) {
    (void)samples;
    ((struct observations *)opaque)->samples += frames;
}

static int16_t input(unsigned port, unsigned device, unsigned index, unsigned id, void *opaque) {
    (void)index; (void)id;
    if (port == 0 && device == RETRO_DEVICE_POINTER) ((struct observations *)opaque)->touch_asked = 1;
    return 0;
}

static void put32(uint8_t *at, uint32_t value) {
    for (int byte = 0; byte < 4; ++byte) at[byte] = (uint8_t)(value >> (8 * byte));
}

/* GBATEK's CRC16 of the header: from 0xFFFF, the reflected polynomial 0xA001. */
static uint16_t crc16(const uint8_t *data, size_t size) {
    uint16_t crc = 0xffff;
    for (size_t at = 0; at < size; ++at) {
        crc ^= data[at];
        for (int bit = 0; bit < 8; ++bit) crc = (crc & 1) ? (uint16_t)((crc >> 1) ^ 0xa001) : (uint16_t)(crc >> 1);
    }
    return crc;
}

/* A 4 KiB game: each processor runs `b .` from main RAM. */
static void make_game(uint8_t game[4096], int valid_checksum) {
    memset(game, 0, 4096);
    memcpy(game, "RAVENTEST", 9);
    memcpy(game + 0x0c, "####", 4);  /* homebrew: no secure area */
    put32(game + 0x20, 0x200);       /* ARM9: offset, entry, address, size */
    put32(game + 0x24, 0x02000000);
    put32(game + 0x28, 0x02000000);
    put32(game + 0x2c, 4);
    put32(game + 0x30, 0x400);       /* ARM7 */
    put32(game + 0x34, 0x02380000);
    put32(game + 0x38, 0x02380000);
    put32(game + 0x3c, 4);
    put32(game + 0x200, 0xeafffffe); /* b . */
    put32(game + 0x400, 0xeafffffe);
    uint16_t crc = crc16(game, 0x15e);
    if (!valid_checksum) crc ^= 1;
    game[0x15e] = (uint8_t)crc;
    game[0x15f] = (uint8_t)(crc >> 8);
}

static void write_game(char name[32], int valid_checksum) {
    uint8_t game[4096];
    make_game(game, valid_checksum);
    snprintf(name, 32, "raven_nds_XXXXXX");
    int fd = mkstemp(name);
    CHECK(fd >= 0);
    CHECK(write(fd, game, sizeof(game)) == (ssize_t)sizeof(game));
    CHECK(close(fd) == 0);
}

static void check_state(raven_frontend *host) {
    size_t size = raven_frontend_state_size(host);
    printf("NDS state: %zu bytes\n", size);
    CHECK(size > 0 && size <= MAX_STATE_BYTES);
    uint8_t *state = malloc(size);
    CHECK(state != NULL);
    CHECK(raven_frontend_save_state(host, state, size));
    CHECK(raven_frontend_run_frame(host) && raven_frontend_run_frame(host));
    CHECK(raven_frontend_load_state(host, state, size));
    CHECK(raven_frontend_run_frame(host));
    free(state);
}

int main(int argc, char **argv) {
    CHECK(argc == 2);
    raven_frontend *host = raven_frontend_create();
    CHECK(host && raven_frontend_open_core(host, argv[1], ".", "."));
    struct observations seen = {0};
    raven_frontend_callbacks callbacks = {.video = video, .audio = audio, .input = input, .userdata = &seen};
    raven_frontend_set_callbacks(host, &callbacks);
    raven_core_info info;
    CHECK(raven_frontend_get_info(host, &info) && strcmp(info.extensions, "nds") == 0);
    const char *layout = raven_frontend_option_value(host, "ravenemu_nds_screen_layout");
    CHECK(layout && strcmp(layout, "top_bottom") == 0);

    char broken[32], game[32];
    write_game(broken, 0);
    write_game(game, 1);
    CHECK(!raven_frontend_load_rom_file(host, broken, "broken.nds"));
    CHECK(raven_frontend_load_rom_file(host, game, "raventest.nds"));
    CHECK(raven_frontend_get_info(host, &info));
    CHECK(info.width == 256 && info.height == 384);
    CHECK(info.aspect_ratio > 0.666 && info.aspect_ratio < 0.667);  /* square pixels */
    CHECK(info.fps > 59.8 && info.fps < 59.9);
    CHECK(info.sample_rate > 32728.0 && info.sample_rate < 32729.0);
    for (int frame = 0; frame < 3; ++frame) CHECK(raven_frontend_run_frame(host));
    CHECK(seen.frames == 3 && seen.width == 256 && seen.height == 384);
    CHECK(seen.pixel_format == RETRO_PIXEL_FORMAT_XRGB8888 && seen.pitch == 256 * 4);
    CHECK(seen.touch_asked && seen.samples > 0);

    // Side by side: the next picture is twice as wide and half as tall.
    CHECK(raven_frontend_set_option(host, "ravenemu_nds_screen_layout", "left_right"));
    CHECK(raven_frontend_run_frame(host));
    CHECK(seen.width == 512 && seen.height == 192);
    CHECK(raven_frontend_get_info(host, &info));
    CHECK(info.width == 512 && info.height == 192 && info.aspect_ratio > 2.66 && info.aspect_ratio < 2.67);

    check_state(host);
    CHECK(raven_frontend_player_battery_size(host, 0) == 1024u * 1024u);
    raven_frontend_destroy(host);
    CHECK(unlink(broken) == 0 && unlink(game) == 0);
    puts("RavenEmu Nintendo DS core test passed");
    return 0;
}
