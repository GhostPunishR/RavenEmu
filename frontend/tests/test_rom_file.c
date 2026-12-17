/* raven_frontend_load_rom_file: a game read from a file, mapped rather than
 * copied, with the files it must refuse. */
#include <ravenemu/frontend.h>

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#define CHECK(condition) do { if (!(condition)) { \
    fprintf(stderr, "%s:%d: CHECK failed: %s\n", __FILE__, __LINE__, #condition); \
    exit(1); } } while (0)

static void video(const raven_video_frame *frame, void *opaque) { (void)frame; (void)opaque; }
static void audio(const int16_t *samples, size_t frames, void *opaque) {
    (void)samples; (void)frames; (void)opaque;
}
static int16_t input(unsigned port, unsigned device, unsigned index, unsigned id, void *opaque) {
    (void)port; (void)device; (void)index; (void)id; (void)opaque;
    return 0;
}

/* A file of the given bytes in the working directory; its name in `name`. */
static void write_file(char name[32], const void *bytes, size_t size) {
    snprintf(name, 32, "raven_rom_file_XXXXXX");
    int fd = mkstemp(name);
    CHECK(fd >= 0);
    CHECK(write(fd, bytes, size) == (ssize_t)size);
    CHECK(close(fd) == 0);
}

int main(int argc, char **argv) {
    CHECK(argc == 2);
    raven_frontend *host = raven_frontend_create();
    CHECK(host != NULL);
    CHECK(!raven_frontend_load_rom_file(host, "game.rvn", NULL));  /* no core */
    CHECK(raven_frontend_open_core(host, argv[1], ".", "."));
    raven_frontend_callbacks callbacks = {.video = video, .audio = audio, .input = input};
    raven_frontend_set_callbacks(host, &callbacks);

    char valid[32], invalid[32], empty[32], large[32];
    write_file(valid, "RVN1", 4);
    write_file(invalid, "RVN0", 4);
    write_file(empty, "", 0);
    write_file(large, "RVN1", 4);
    // One byte more than the largest DS card, without taking the space.
    CHECK(truncate(large, (off_t)RAVEN_FRONTEND_MAX_ROM_FILE + 1) == 0);

    CHECK(!raven_frontend_load_rom_file(host, NULL, NULL));
    CHECK(!raven_frontend_load_rom_file(host, "/missing/game.rvn", NULL));
    CHECK(strcmp(raven_frontend_last_error(host), "ROM file unreadable, empty or too large") == 0);
    CHECK(!raven_frontend_load_rom_file(host, ".", NULL));  /* a directory */
    CHECK(!raven_frontend_load_rom_file(host, empty, NULL));
    CHECK(!raven_frontend_load_rom_file(host, large, NULL));
    CHECK(raven_frontend_players(host) == 0);
    CHECK(!raven_frontend_load_rom_file(host, invalid, "wrong.rvn"));
    CHECK(strcmp(raven_frontend_last_error(host), "Libretro core rejected the ROM") == 0);
    CHECK(raven_frontend_players(host) == 0);

    // The core reads the file's bytes and plays them.
    CHECK(raven_frontend_load_rom_file(host, valid, "demo.rvn"));
    CHECK(raven_frontend_players(host) == 1);
    CHECK(raven_frontend_run_frame(host));
    // Another game, from memory, replaces the mapped one.
    CHECK(raven_frontend_load_rom(host, "RVN1", 4, "demo.rvn"));
    CHECK(raven_frontend_run_frame(host));
    CHECK(raven_frontend_load_rom_file(host, valid, NULL));
    raven_frontend_unload(host);
    CHECK(raven_frontend_players(host) == 0);
    CHECK(!raven_frontend_run_frame(host));
    // A file loaded again after an unload, then the core closed with it.
    CHECK(raven_frontend_load_rom_file(host, valid, NULL));
    raven_frontend_destroy(host);

    CHECK(unlink(valid) == 0 && unlink(invalid) == 0 && unlink(empty) == 0 && unlink(large) == 0);
    puts("RavenEmu ROM file test passed");
    return 0;
}
