/* RavenCore's Nintendo 64 core through the frontend: a game read from its
 * file in each byte order, the controller's buttons and both sticks, a
 * picture always shown in 4:3, the Rumble Pak option, an instant state, the
 * save memory and a GameShark code. The game is made by n64_game.h. */
#include "n64_game.h"

#include <ravenemu/frontend.h>
#include <libretro.h>

#include <stdio.h>
#include <stdlib.h>
#include <unistd.h>

#define CHECK(condition) do { if (!(condition)) { \
    fprintf(stderr, "%s:%d: CHECK failed: %s\n", __FILE__, __LINE__, #condition); \
    exit(1); } } while (0)

/* The limits the Android bridge puts on an instant state and a save file. */
#define MAX_STATE_BYTES (16u * 1024u * 1024u)
#define MAX_BATTERY_BYTES (1024u * 1024u)

struct console {
    unsigned frames, width, height, pixel_format;
    uint32_t pixels[4];  /* The game's: see n64_game.h. */
    size_t samples;
    unsigned held;
    int16_t sticks[2][2];
};

static void video(const raven_video_frame *frame, void *opaque) {
    struct console *console = opaque;
    if (!frame->pixels) return;
    console->frames++;
    console->width = frame->width;
    console->height = frame->height;
    console->pixel_format = frame->pixel_format;
    memcpy(console->pixels, frame->pixels, sizeof(console->pixels));
    for (int i = 0; i < 4; ++i) console->pixels[i] &= 0xffffff;
}

static void audio(const int16_t *samples, size_t frames, void *opaque) {
    (void)samples;
    ((struct console *)opaque)->samples += frames;
}

static int16_t input(unsigned port, unsigned device, unsigned index, unsigned id, void *opaque) {
    const struct console *console = opaque;
    if (port) return 0;
    if (device == RETRO_DEVICE_ANALOG) return index < 2 && id < 2 ? console->sticks[index][id] : 0;
    return device == RETRO_DEVICE_JOYPAD && id < 16 ? (console->held >> id) & 1 : 0;
}

static void run(raven_frontend *host, int frames) {
    while (frames--) CHECK(raven_frontend_run_frame(host));
}

/* order: the place in the file of each byte of a word (0123: .z64). */
static void write_game(char name[32], const uint8_t game[N64_GAME_BYTES], const char *order) {
    uint8_t shuffled[N64_GAME_BYTES];
    for (size_t at = 0; at < sizeof(shuffled); ++at) shuffled[at] = game[(at & ~(size_t)3) + (size_t)(order[at & 3] - '0')];
    snprintf(name, 32, "raven_n64_XXXXXX");
    const int fd = mkstemp(name);
    CHECK(fd >= 0 && write(fd, shuffled, sizeof(shuffled)) == (ssize_t)sizeof(shuffled) && close(fd) == 0);
}

static void check_buttons(raven_frontend *host, struct console *console) {
    CHECK(console->pixels[0] == 0 && console->pixels[1] == 0);
    static const struct { unsigned id; uint32_t button; } keys[] = {
        {RETRO_DEVICE_ID_JOYPAD_B, 0x8000}, {RETRO_DEVICE_ID_JOYPAD_Y, 0x4000}, {RETRO_DEVICE_ID_JOYPAD_L2, 0x2000},
        {RETRO_DEVICE_ID_JOYPAD_START, 0x1000}, {RETRO_DEVICE_ID_JOYPAD_UP, 0x0800},
        {RETRO_DEVICE_ID_JOYPAD_DOWN, 0x0400}, {RETRO_DEVICE_ID_JOYPAD_LEFT, 0x0200},
        {RETRO_DEVICE_ID_JOYPAD_RIGHT, 0x0100}, {RETRO_DEVICE_ID_JOYPAD_L, 0x0020},
        {RETRO_DEVICE_ID_JOYPAD_R, 0x0010}, {RETRO_DEVICE_ID_JOYPAD_SELECT, 0x0008},
        {RETRO_DEVICE_ID_JOYPAD_A, 0x0004}, {RETRO_DEVICE_ID_JOYPAD_X, 0x0002}, {RETRO_DEVICE_ID_JOYPAD_R2, 0x0001}};
    for (size_t i = 0; i < sizeof(keys) / sizeof(keys[0]); ++i) {
        console->held = 1u << keys[i].id;
        run(host, 3);
        CHECK(console->pixels[0] == keys[i].button << 8);
    }
    console->held = 0;
    /* Half way left and all the way down: 40 and 80 of the stick's units. */
    console->sticks[0][0] = -0x4000;
    console->sticks[0][1] = 0x7fff;
    run(host, 3);
    CHECK(console->pixels[1] == (0xd8u << 16 | 0xb0u << 8));
    console->sticks[0][0] = console->sticks[0][1] = 0;
    console->sticks[1][1] = 0x7fff;  /* the right stick down: C-Down */
    run(host, 3);
    CHECK(console->pixels[0] == 0x0004u << 8 && console->pixels[1] == 0);
    console->sticks[1][1] = 0;
    run(host, 3);
}

/* A picture twice as fine keeps the television's shape. */
static void check_picture(raven_frontend *host, struct console *console) {
    raven_core_info info;
    CHECK(console->width == 320 && console->height > 200 && console->height <= 240);
    console->held = 1u << RETRO_DEVICE_ID_JOYPAD_START;
    run(host, 4);
    CHECK(console->width == 640);
    CHECK(raven_frontend_get_info(host, &info) && info.width == 640);
    CHECK(info.aspect_ratio > 1.333 && info.aspect_ratio < 1.334);
    console->held = 0;
    run(host, 4);
    CHECK(console->width == 320 && raven_frontend_get_info(host, &info) && info.width == 320);
}

static void check_state(raven_frontend *host, struct console *console) {
    const size_t size = raven_frontend_state_size(host);
    printf("Nintendo 64 state: %zu bytes\n", size);
    CHECK(size > 0 && size <= MAX_STATE_BYTES);
    uint8_t *state = malloc(size);
    CHECK(state != NULL && raven_frontend_save_state(host, state, size));
    const uint32_t counted = console->pixels[2];
    run(host, 5);
    CHECK(console->pixels[2] == counted + 5);
    CHECK(raven_frontend_load_state(host, state, size));
    run(host, 1);
    CHECK(console->pixels[2] == counted + 1);
    free(state);
}

static void check_cheats(raven_frontend *host, struct console *console) {
    char reason[256];
    /* The fourth pixel, which the game leaves black; one line, as the player keeps codes. */
    const char *codes[] = {"8110000C 1234+8110000E 5678", "zzz"};
    CHECK(console->pixels[3] == 0);
    CHECK(raven_frontend_set_cheats(host, codes, 1, reason, sizeof(reason)) == -1);
    run(host, 3);
    CHECK(console->pixels[3] == 0x123456);
    CHECK(raven_frontend_set_cheats(host, codes, 2, reason, sizeof(reason)) == 1 && reason[0]);
    CHECK(raven_frontend_set_cheats(host, codes, 0, reason, sizeof(reason)) == -1);
}

int main(int argc, char **argv) {
    CHECK(argc == 2);
    raven_frontend *host = raven_frontend_create();
    CHECK(host && raven_frontend_open_core(host, argv[1], ".", "."));
    struct console console = {0};
    raven_frontend_callbacks callbacks = {.video = video, .audio = audio, .input = input, .userdata = &console};
    raven_frontend_set_callbacks(host, &callbacks);
    raven_core_info info;
    CHECK(raven_frontend_get_info(host, &info) && strcmp(info.extensions, "z64|n64|v64|ndd") == 0);
    CHECK(strcmp(raven_frontend_option_value(host, "ravenemu_n64_accessory_1"), "auto") == 0);
    CHECK(raven_frontend_set_option(host, "ravenemu_n64_accessory_1", "rumble_pak"));

    uint8_t game[N64_GAME_BYTES];
    n64_make_game(game);
    static const char *const orders[] = {"0123", "1032", "3210"};  /* .z64, .v64, .n64 */
    char file[32];
    for (size_t order = 0; order < 3; ++order) {
        write_game(file, game, orders[order]);
        CHECK(raven_frontend_load_rom_file(host, file, "raven.n64"));
        run(host, 10);
        CHECK(console.pixels[0] == 0 && console.width == 320);
        CHECK(unlink(file) == 0);
    }
    game[0] = 0x12;
    write_game(file, game, "0123");
    CHECK(!raven_frontend_load_rom_file(host, file, "broken.z64") && unlink(file) == 0);
    game[0] = 0x80;
    write_game(file, game, "0123");
    CHECK(raven_frontend_load_rom_file(host, file, "raven.z64"));
    CHECK(raven_frontend_get_info(host, &info));
    CHECK(info.fps > 59.7 && info.fps < 60.0 && info.sample_rate == 48000.0);
    CHECK(info.aspect_ratio > 1.333 && info.aspect_ratio < 1.334);
    console.samples = 0;
    run(host, 60);
    CHECK(console.pixel_format == RETRO_PIXEL_FORMAT_XRGB8888);
    CHECK(console.samples > 47000 && console.samples < 49000);

    check_buttons(host, &console);
    check_picture(host, &console);
    check_state(host, &console);
    check_cheats(host, &console);
    const size_t battery = raven_frontend_player_battery_size(host, 0);
    CHECK(battery == 264224 && battery <= MAX_BATTERY_BYTES);
    raven_frontend_destroy(host);
    CHECK(unlink(file) == 0);
    puts("RavenEmu Nintendo 64 core test passed");
    return 0;
}
