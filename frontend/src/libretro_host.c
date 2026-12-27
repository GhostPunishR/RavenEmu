#include <ravenemu/frontend.h>
#include <libretro.h>
#include "frontend_internal.h"
#include "libretro_host.h"

#include <dlfcn.h>
#include <fcntl.h>
#include <stdarg.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

/* Libretro callbacks have no userdata. This first slice deliberately permits
 * one live Libretro instance at a time; all calls must remain serialized. */
static raven_frontend *active = NULL;

static char *copy_string(const char *value) {
    if (!value) value = "";
    size_t size = strlen(value) + 1;
    char *result = (char *)malloc(size);
    if (result) memcpy(result, value, size);
    return result;
}

static raven_option *find_option(const raven_frontend *host, const char *key) {
    return host ? raven_options_find(&host->options, key) : NULL;
}

static void set_error(raven_frontend *host, const char *message) {
    if (host) snprintf(host->error, sizeof(host->error), "%s", message);
}

static void core_log(enum retro_log_level level, const char *fmt, ...) {
    (void)level;
    va_list args;
    va_start(args, fmt);
    vfprintf(stderr, fmt, args);
    va_end(args);
}

static bool host_rumble(unsigned port, enum retro_rumble_effect effect, uint16_t strength) {
    if (!active || !active->callbacks.rumble) return false;
    return active->callbacks.rumble(port, (unsigned)effect, strength, active->callbacks.userdata) != 0;
}

static bool host_sensor_state(unsigned port, enum retro_sensor_action action, unsigned rate) {
    if (!active || !active->callbacks.sensor_state) return false;
    return active->callbacks.sensor_state(port, (unsigned)action, rate, active->callbacks.userdata) != 0;
}

static float host_sensor_input(unsigned port, unsigned id) {
    if (!active || !active->callbacks.sensor_input) return 0.0f;
    return active->callbacks.sensor_input(port, id, active->callbacks.userdata);
}

/* Keep a message as valid UTF-8 of one to three bytes per character: a
 * malformed byte or a 4-byte character becomes '?', and the end never cuts
 * a character in two. */
static void keep_message(raven_frontend *host, const char *text) {
    if (!text || !*text) return;
    const unsigned char *in = (const unsigned char *)text;
    size_t out = 0;
    while (*in && out + 1 < sizeof(host->message)) {
        size_t length = *in < 0x80 ? 1 : (*in & 0xe0) == 0xc0 ? 2 : (*in & 0xf0) == 0xe0 ? 3 : 0;
        for (size_t i = 1; i < length; ++i)
            if ((in[i] & 0xc0) != 0x80) length = 0;
        if (length == 2 && *in < 0xc2) length = 0;  /* overlong */
        if (length == 3 && ((*in == 0xe0 && in[1] < 0xa0) || (*in == 0xed && in[1] >= 0xa0)))
            length = 0;  /* overlong, or a UTF-16 surrogate */
        if (!length) {
            host->message[out++] = '?';
            ++in;
            while ((*in & 0xc0) == 0x80) ++in;  /* the rest of a bad character */
            continue;
        }
        if (out + length >= sizeof(host->message)) break;
        memcpy(host->message + out, in, length);
        out += length;
        in += length;
    }
    host->message[out] = 0;
    host->message_pending = out > 0;
    if (out > 0) ++host->message_serial;
}

static void forget_memory_map(raven_frontend *host) {
    free(host->memory_descriptors);
    host->memory_descriptors = NULL;
    host->memory_map.descriptors = NULL;
    host->memory_map.num_descriptors = 0;
}

/* RavenCore declares its achievement memory as it loads a game; RetroArch
 * keeps the descriptors, and so do we, whole. */
static bool keep_memory_map(raven_frontend *host, const struct retro_memory_map *map) {
    if (!map || (map->num_descriptors && !map->descriptors) || map->num_descriptors > 4096) return false;
    struct retro_memory_descriptor *copy = NULL;
    if (map->num_descriptors) {
        copy = (struct retro_memory_descriptor *)malloc(sizeof(*copy) * map->num_descriptors);
        if (!copy) return false;
        memcpy(copy, map->descriptors, sizeof(*copy) * map->num_descriptors);
    }
    forget_memory_map(host);
    host->memory_descriptors = copy;
    host->memory_map.descriptors = copy;
    host->memory_map.num_descriptors = map->num_descriptors;
    return true;
}

const struct retro_memory_map *raven_frontend_memory_map(const raven_frontend *host) {
    return host && host->loaded && host->memory_map.num_descriptors ? &host->memory_map : NULL;
}

const void *raven_frontend_mapped_rom(const raven_frontend *host, size_t *size) {
    const int mapped = host && host->loaded && host->rom_map;
    if (size) *size = mapped ? host->rom_map_size : 0;
    return mapped ? host->rom_map : NULL;
}

void *raven_frontend_core_memory(const raven_frontend *host, unsigned id, size_t *size) {
    if (size) *size = 0;
    if (!host || !host->loaded || active != host) return NULL;
    void *data = host->api.get_memory_data(id);
    const size_t length = data ? host->api.get_memory_size(id) : 0;
    if (size) *size = length;
    return length ? data : NULL;
}

/* Only the "link" subsystem is used: two games, each with one battery SRAM.
 * The declaration ends at an entry without ident; at most 64 are read. */
static bool keep_link_subsystem(raven_frontend *host, const struct retro_subsystem_info *info) {
    host->link_available = 0;
    if (!info) return false;
    for (unsigned i = 0; i < 64 && info[i].ident; ++i) {
        const struct retro_subsystem_info *one = &info[i];
        if (strcmp(one->ident, "link") != 0 || one->num_roms != 2 || !one->roms) continue;
        if (!one->roms[0].memory || !one->roms[0].num_memory ||
            !one->roms[1].memory || !one->roms[1].num_memory) continue;
        host->link_id = one->id;
        host->link_memory[0] = one->roms[0].memory[0].type;
        host->link_memory[1] = one->roms[1].memory[0].type;
        host->link_available = 1;
        break;
    }
    return true;
}

/* The picture's size or shape changed during the game, within the maximum
 * given at load: Nintendo DS screens moved, Nintendo 64 video modes. */
static bool keep_geometry(raven_frontend *host, const struct retro_game_geometry *shape) {
    if (!shape) return false;
    host->av.geometry.base_width = shape->base_width;
    host->av.geometry.base_height = shape->base_height;
    host->av.geometry.aspect_ratio = shape->aspect_ratio;
    return true;
}

/* The core's messages to the player. */
static bool message_environment(unsigned command, void *data) {
    switch (command) {
        case RETRO_ENVIRONMENT_GET_MESSAGE_INTERFACE_VERSION:
            if (!data) return false;
            *(unsigned *)data = 1;
            return true;
        case RETRO_ENVIRONMENT_SET_MESSAGE: {
            const struct retro_message *message = (const struct retro_message *)data;
            if (!message) return false;
            keep_message(active, message->msg);
            return true;
        }
        case RETRO_ENVIRONMENT_SET_MESSAGE_EXT: {
            const struct retro_message_ext *message = (const struct retro_message_ext *)data;
            if (!message) return false;
            if (message->target != RETRO_MESSAGE_TARGET_LOG && message->level != RETRO_LOG_DEBUG)
                keep_message(active, message->msg);
            return true;
        }
        default:
            return false;
    }
}

/* The core's options, declared then read. */
static bool option_environment(unsigned command, void *data) {
    switch (command) {
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
            if (!data) return false;
            *(unsigned *)data = 2;
            return true;
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2:
            return raven_options_declare_v2(&active->options, (const struct retro_core_options_v2 *)data);
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL:
            return data && raven_options_declare_v2(&active->options, ((const struct retro_core_options_v2_intl *)data)->us);
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS:
            return raven_options_declare_v1(&active->options, (const struct retro_core_option_definition *)data);
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL:
            return data && raven_options_declare_v1(&active->options, ((const struct retro_core_options_intl *)data)->us);
        case RETRO_ENVIRONMENT_SET_VARIABLES:
            return raven_options_declare_variables(&active->options, (const struct retro_variable *)data);
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
            if (!data) return false;
            *(bool *)data = active->options_updated != 0;
            active->options_updated = 0;
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE: {
            struct retro_variable *variable = (struct retro_variable *)data;
            if (!variable) return false;
            const raven_option *option = find_option(active, variable->key);
            variable->value = option ? option->values[option->selected] : NULL;
            return option != NULL;
        }
        default:
            return false;
    }
}

static bool environment(unsigned command, void *data) {
    if (!active) return false;
    switch (command) {
        case RETRO_ENVIRONMENT_SET_SUBSYSTEM_INFO:
            return keep_link_subsystem(active, (const struct retro_subsystem_info *)data);
        case RETRO_ENVIRONMENT_SET_MEMORY_MAPS:
            return keep_memory_map(active, (const struct retro_memory_map *)data);
        case RETRO_ENVIRONMENT_SET_SUPPORT_ACHIEVEMENTS:
            return data != NULL;
        case RETRO_ENVIRONMENT_GET_RUMBLE_INTERFACE:
            if (!data || !active->callbacks.rumble) return false;
            ((struct retro_rumble_interface *)data)->set_rumble_state = host_rumble;
            return true;
        case RETRO_ENVIRONMENT_GET_SENSOR_INTERFACE: {
            if (!data || !active->callbacks.sensor_state || !active->callbacks.sensor_input) return false;
            struct retro_sensor_interface *sensors = (struct retro_sensor_interface *)data;
            sensors->set_sensor_state = host_sensor_state;
            sensors->get_sensor_input = host_sensor_input;
            return true;
        }
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
            if (!data) return false;
            const enum retro_pixel_format format = *(const enum retro_pixel_format *)data;
            if (format != RETRO_PIXEL_FORMAT_0RGB1555 &&
                format != RETRO_PIXEL_FORMAT_RGB565 &&
                format != RETRO_PIXEL_FORMAT_XRGB8888) return false;
            active->pixel_format = (unsigned)format;
            return true;
        }
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            if (!data) return false;
            *(bool *)data = true;
            return true;
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
            if (!data) return false;
            *(const char **)data = active->system_directory;
            return true;
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            if (!data) return false;
            *(const char **)data = active->save_directory;
            return true;
        case RETRO_ENVIRONMENT_GET_CORE_ASSETS_DIRECTORY:
            if (!data) return false;
            *(const char **)data = active->system_directory;
            return true;
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
            return true;
        case RETRO_ENVIRONMENT_SET_GEOMETRY:
            return keep_geometry(active, (const struct retro_game_geometry *)data);
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            if (!data) return false;
            ((struct retro_log_callback *)data)->log = core_log;
            return true;
        case RETRO_ENVIRONMENT_GET_AUDIO_VIDEO_ENABLE:
            if (!data) return false;
            /* Replayed frames are neither shown nor heard: the core may skip
             * drawing them. */
            *(int *)data = active->preempt_replaying ? 0 : RETRO_AV_ENABLE_VIDEO | RETRO_AV_ENABLE_AUDIO;
            return true;
        case RETRO_ENVIRONMENT_SET_SERIALIZATION_QUIRKS:
            if (!data) return false;
            /* Honoured: an incomplete state turns preemptive frames off, one
             * valid only after a frame waits for it, and the size is read
             * again before each save. */
            *(uint64_t *)data &= RETRO_SERIALIZATION_QUIRK_INCOMPLETE |
                                 RETRO_SERIALIZATION_QUIRK_MUST_INITIALIZE |
                                 RETRO_SERIALIZATION_QUIRK_CORE_VARIABLE_SIZE;
            active->serialization_quirks = *(uint64_t *)data;
            return true;
        case RETRO_ENVIRONMENT_GET_LANGUAGE:
            if (!data) return false;
            *(unsigned *)data = RETRO_LANGUAGE_FRENCH;
            return true;
        /* Features not yet exposed: hardware rendering, option visibility,
         * and subsystems other than "link". */
        default:
            return message_environment(command, data) || option_environment(command, data);
    }
}

static void on_video(const void *pixels, unsigned width, unsigned height, size_t pitch) {
    if (!active || !active->callbacks.video || active->preempt_replaying) return;
    raven_video_frame frame = {pixels, width, height, pitch, active->pixel_format};
    active->callbacks.video(&frame, active->callbacks.userdata);
}

static void on_audio_sample(int16_t left, int16_t right) {
    if (!active || !active->callbacks.audio || active->preempt_replaying) return;
    int16_t sample[] = {left, right};
    active->callbacks.audio(sample, 1, active->callbacks.userdata);
}

static size_t on_audio_batch(const int16_t *samples, size_t frames) {
    if (active && active->callbacks.audio && samples && !active->preempt_replaying)
        active->callbacks.audio(samples, frames, active->callbacks.userdata);
    return frames;
}

static void on_input_poll(void) { /* Input sampled by the embedding platform. */ }

static int16_t on_input_state(unsigned port, unsigned device, unsigned index, unsigned id) {
    if (!active || !active->callbacks.input) return 0;
    return active->callbacks.input(port, device, index, id, active->callbacks.userdata);
}

raven_frontend *raven_frontend_create(void) {
    return (raven_frontend *)calloc(1, sizeof(raven_frontend));
}

void raven_frontend_set_callbacks(raven_frontend *host,
                                  const raven_frontend_callbacks *callbacks) {
    if (!host) return;
    if (callbacks) host->callbacks = *callbacks;
    else memset(&host->callbacks, 0, sizeof(host->callbacks));
}

void raven_frontend_unload(raven_frontend *host) {
    if (!host) return;
    if (host->loaded && host->api.unload_game) host->api.unload_game();
    host->loaded = 0;
    host->preempt_ran = 0;
    raven_preempt_free(host);
    forget_memory_map(host);
    free(host->rom);
    host->rom = NULL;
    if (host->rom_map) munmap(host->rom_map, host->rom_map_size);
    host->rom_map = NULL;
    host->rom_map_size = 0;
    free(host->rom_path);
    host->rom_path = NULL;
    free(host->rom2);
    host->rom2 = NULL;
    free(host->rom_path2);
    host->rom_path2 = NULL;
    host->players = 0;
    memset(&host->av, 0, sizeof(host->av));
}

void raven_frontend_close_core(raven_frontend *host) {
    if (!host) return;
    raven_frontend_unload(host);
    if (host->initialized && host->api.deinit) host->api.deinit();
    host->initialized = 0;
    if (host->library) dlclose(host->library);
    host->library = NULL;
    if (active == host) active = NULL;
    raven_options_clear(&host->options);
    host->options_updated = 0;
    host->message_pending = 0;
    host->serialization_quirks = 0;
    host->link_available = 0;
    free(host->system_directory);
    free(host->save_directory);
    host->system_directory = NULL;
    host->save_directory = NULL;
    memset(&host->api, 0, sizeof(host->api));
    memset(&host->system, 0, sizeof(host->system));
}

void raven_frontend_destroy(raven_frontend *host) {
    if (!host) return;
    raven_frontend_close_core(host);
    free(host);
}

int raven_frontend_open_core(raven_frontend *host, const char *library_path,
                            const char *system_directory, const char *save_directory) {
    if (!host || !library_path || !*library_path) return 0;
    if (active && active != host) {
        set_error(host, "A Libretro core is already active");
        return 0;
    }
    raven_frontend_close_core(host);
    host->error[0] = 0;
    host->system_directory = copy_string(system_directory);
    host->save_directory = copy_string(save_directory);
    if (!host->system_directory || !host->save_directory) {
        set_error(host, "Unable to allocate core paths");
        goto failed;
    }
    host->library = dlopen(library_path, RTLD_NOW | RTLD_LOCAL);
    if (!host->library) {
        const char *reason = dlerror();
        set_error(host, reason ? reason : "Unable to open Libretro library");
        goto failed;
    }
    /* POSIX dlsym() supports functions. memcpy avoids a direct cast to a
     * function pointer, forbidden by ISO C but defined on POSIX platforms. */
#define RESOLVE(name) do { \
    void *symbol = dlsym(host->library, "retro_" #name); \
    if (!symbol) { set_error(host, "Missing Libretro symbol: retro_" #name); goto failed; } \
    memcpy(&host->api.name, &symbol, sizeof(host->api.name)); \
} while (0)
    RESOLVE(api_version);
    RESOLVE(set_environment);
    RESOLVE(set_video_refresh);
    RESOLVE(set_audio_sample);
    RESOLVE(set_audio_sample_batch);
    RESOLVE(set_input_poll);
    RESOLVE(set_input_state);
    RESOLVE(init);
    RESOLVE(deinit);
    RESOLVE(get_system_info);
    RESOLVE(get_system_av_info);
    RESOLVE(load_game);
    RESOLVE(unload_game);
    RESOLVE(run);
    {
        void *symbol = dlsym(host->library, "retro_reset");
        if (symbol) memcpy(&host->api.reset, &symbol, sizeof(host->api.reset));
        symbol = dlsym(host->library, "retro_load_game_special");
        if (symbol) memcpy(&host->api.load_game_special, &symbol, sizeof(host->api.load_game_special));
        symbol = dlsym(host->library, "retro_cheat_reset");
        if (symbol) memcpy(&host->api.cheat_reset, &symbol, sizeof(host->api.cheat_reset));
        symbol = dlsym(host->library, "retro_cheat_set");
        if (symbol) memcpy(&host->api.cheat_set, &symbol, sizeof(host->api.cheat_set));
    }
    RESOLVE(get_memory_data);
    RESOLVE(get_memory_size);
    RESOLVE(serialize_size);
    RESOLVE(serialize);
    RESOLVE(unserialize);
#undef RESOLVE
    if (host->api.api_version() != RETRO_API_VERSION) {
        set_error(host, "Incompatible Libretro API version");
        goto failed;
    }
    active = host;
    host->pixel_format = RETRO_PIXEL_FORMAT_0RGB1555;
    host->api.set_environment(environment);
    host->api.set_video_refresh(on_video);
    host->api.set_audio_sample(on_audio_sample);
    host->api.set_audio_sample_batch(on_audio_batch);
    host->api.set_input_poll(on_input_poll);
    host->api.set_input_state(on_input_state);
    host->api.init();
    host->initialized = 1;
    host->api.get_system_info(&host->system);
    return 1;

failed:
    raven_frontend_close_core(host);
    return 0;
}

/* Hands the game kept by the host to the core. */
static int start_game(raven_frontend *host, const void *data, size_t size) {
    host->options_updated = 0;  /* The core reads every option as the game loads. */
    struct retro_game_info game = {host->rom_path, data, size, NULL};
    if (!host->api.load_game(&game)) {
        set_error(host, "Libretro core rejected the ROM");
        raven_frontend_unload(host);
        return 0;
    }
    host->loaded = 1;
    host->players = 1;
    host->api.get_system_av_info(&host->av);
    return 1;
}

int raven_frontend_load_rom(raven_frontend *host, const void *rom,
                            size_t size, const char *path) {
    if (!host || !host->initialized || !rom || !size || active != host) {
        set_error(host, "Core not opened or ROM is empty");
        return 0;
    }
    raven_frontend_unload(host);
    host->rom = malloc(size);
    host->rom_path = copy_string(path);
    if (!host->rom || !host->rom_path) {
        set_error(host, "Unable to allocate ROM");
        raven_frontend_unload(host);
        return 0;
    }
    memcpy(host->rom, rom, size);
    return start_game(host, host->rom, size);
}

int raven_frontend_load_rom_file(raven_frontend *host, const char *file,
                                 const char *path) {
    if (!host || !host->initialized || !file || active != host) {
        set_error(host, "Core not opened or no ROM file");
        return 0;
    }
    raven_frontend_unload(host);
    int fd = open(file, O_RDONLY | O_CLOEXEC);
    struct stat info;
    void *map = MAP_FAILED;
    size_t size = 0;
    if (fd >= 0 && !fstat(fd, &info) && S_ISREG(info.st_mode) && info.st_size > 0 &&
        (uintmax_t)info.st_size <= RAVEN_FRONTEND_MAX_ROM_FILE) {
        size = (size_t)info.st_size;
        map = mmap(NULL, size, PROT_READ, MAP_PRIVATE, fd, 0);
    }
    if (fd >= 0) close(fd);
    if (map == MAP_FAILED) {
        set_error(host, "ROM file unreadable, empty or too large");
        return 0;
    }
    host->rom_map = map;
    host->rom_map_size = size;
    host->rom_path = copy_string(path ? path : file);
    if (!host->rom_path) {
        set_error(host, "Unable to allocate ROM");
        raven_frontend_unload(host);
        return 0;
    }
    return start_game(host, map, size);
}

int raven_frontend_load_linked(raven_frontend *host, const void *const roms[2],
                               const size_t sizes[2], const char *const paths[2]) {
    if (!host || !host->initialized || active != host || !roms || !sizes || !roms[0] || !roms[1] ||
        !sizes[0] || !sizes[1]) {
        set_error(host, "Core not opened or ROM is empty");
        return 0;
    }
    if (!host->link_available || !host->api.load_game_special) {
        set_error(host, "Core has no link subsystem");
        return 0;
    }
    raven_frontend_unload(host);
    host->rom = malloc(sizes[0]);
    host->rom2 = malloc(sizes[1]);
    host->rom_path = copy_string(paths ? paths[0] : NULL);
    host->rom_path2 = copy_string(paths ? paths[1] : NULL);
    if (!host->rom || !host->rom2 || !host->rom_path || !host->rom_path2) {
        set_error(host, "Unable to allocate ROM");
        raven_frontend_unload(host);
        return 0;
    }
    memcpy(host->rom, roms[0], sizes[0]);
    memcpy(host->rom2, roms[1], sizes[1]);
    host->options_updated = 0;
    struct retro_game_info games[2] = {
        {host->rom_path, host->rom, sizes[0], NULL},
        {host->rom_path2, host->rom2, sizes[1], NULL},
    };
    if (!host->api.load_game_special(host->link_id, games, 2)) {
        set_error(host, "Libretro core rejected the linked games");
        raven_frontend_unload(host);
        return 0;
    }
    host->loaded = 1;
    host->players = 2;
    host->api.get_system_av_info(&host->av);
    return 1;
}

unsigned raven_frontend_players(const raven_frontend *host) {
    return host && host->loaded && active == host ? host->players : 0;
}

int raven_frontend_run_frame(raven_frontend *host) {
    if (!host || !host->loaded || active != host) {
        set_error(host, "No active game");
        return 0;
    }
    raven_preempt_before_frame(host);
    host->api.run();
    host->preempt_ran = 1;
    return 1;
}

int raven_frontend_reset(raven_frontend *host) {
    if (!host || !host->loaded || active != host || !host->api.reset) return 0;
    /* The frames kept behind belong to the game before the restart. */
    raven_preempt_forget(host);
    host->api.reset();
    return 1;
}

int raven_frontend_set_cheats(raven_frontend *host, const char *const *codes, size_t count,
                              char *reason, size_t reason_size) {
    if (reason && reason_size) reason[0] = 0;
    if (!host || !host->loaded || active != host || !host->api.cheat_reset || !host->api.cheat_set ||
        (count && !codes) || count > RAVEN_FRONTEND_CHEATS_MAX)
        return -2;
    /* The frames kept behind ran without these cheats. */
    raven_preempt_forget(host);
    host->api.cheat_reset();
    int refused = -1;
    for (size_t i = 0; i < count; ++i) {
        const unsigned before = host->message_serial;
        host->api.cheat_set((unsigned)i, codes[i] && *codes[i], codes[i] ? codes[i] : "");
        if (host->message_serial == before) continue;
        /* The core says why a code is refused: the caller shows it, once. */
        if (refused < 0) {
            refused = (int)i;
            if (reason && reason_size) {
                strncpy(reason, host->message, reason_size - 1);
                reason[reason_size - 1] = 0;
            }
        }
        host->message_pending = 0;
    }
    return refused;
}

/* The memory type of a player's battery SRAM; 0 when there is no such player. */
static int battery_memory(const raven_frontend *host, unsigned player, unsigned *type) {
    if (!host || !host->loaded || active != host || player >= host->players) return 0;
    *type = host->players > 1 ? host->link_memory[player] : RETRO_MEMORY_SAVE_RAM;
    return 1;
}

size_t raven_frontend_player_battery_size(const raven_frontend *host, unsigned player) {
    unsigned type;
    if (!battery_memory(host, player, &type)) return 0;
    return host->api.get_memory_size(type);
}

int raven_frontend_read_player_battery(const raven_frontend *host, unsigned player,
                                       void *dst, size_t size) {
    unsigned type;
    const size_t expected = raven_frontend_player_battery_size(host, player);
    if (!expected || !dst || expected != size || !battery_memory(host, player, &type)) return 0;
    const void *data = host->api.get_memory_data(type);
    if (!data) return 0;
    memcpy(dst, data, expected);
    return 1;
}

int raven_frontend_restore_player_battery(raven_frontend *host, unsigned player,
                                          const void *src, size_t size) {
    unsigned type;
    const size_t expected = raven_frontend_player_battery_size(host, player);
    if (!expected || !src || expected != size || !battery_memory(host, player, &type)) {
        set_error(host, "Battery SRAM size mismatch");
        return 0;
    }
    void *data = host->api.get_memory_data(type);
    if (!data) {
        set_error(host, "Core does not expose writable battery SRAM");
        return 0;
    }
    memcpy(data, src, expected);
    raven_preempt_forget(host);
    return 1;
}

size_t raven_frontend_state_size(const raven_frontend *host) {
    if (!host || !host->loaded || active != host) return 0;
    return host->api.serialize_size();
}

int raven_frontend_save_state(raven_frontend *host, void *dst, size_t size) {
    size_t expected = raven_frontend_state_size(host);
    if (!expected || !dst || size != expected) return 0;
    return host->api.serialize(dst, size) ? 1 : 0;
}

int raven_frontend_load_state(raven_frontend *host, const void *src, size_t size) {
    if (!host || !host->loaded || active != host || !src || !size) return 0;
    if (!host->api.unserialize(src, size)) {
        set_error(host, "Core rejected save-state data");
        return 0;
    }
    raven_preempt_forget(host);
    return 1;
}

int raven_frontend_get_info(const raven_frontend *host, raven_core_info *out) {
    if (!host || !out || !host->initialized) return 0;
    out->name = host->system.library_name;
    out->version = host->system.library_version;
    out->extensions = host->system.valid_extensions;
    out->width = host->av.geometry.base_width;
    out->height = host->av.geometry.base_height;
    out->aspect_ratio = host->av.geometry.aspect_ratio > 0.0f ? host->av.geometry.aspect_ratio : 0.0;
    out->fps = host->av.timing.fps;
    out->sample_rate = host->av.timing.sample_rate;
    return 1;
}

size_t raven_frontend_option_count(const raven_frontend *host) {
    return host ? host->options.count : 0;
}

int raven_frontend_get_option(const raven_frontend *host, size_t index,
                              raven_core_option *out) {
    if (!host || !out || index >= host->options.count) return 0;
    const raven_option *option = &host->options.items[index];
    out->key = option->key;
    out->label = option->label;
    out->info = option->info;
    out->category = option->category;
    out->value_count = option->value_count;
    out->values = (const char *const *)option->values;
    out->labels = (const char *const *)option->labels;
    out->value = option->values[option->selected];
    return 1;
}

const char *raven_frontend_option_value(const raven_frontend *host, const char *key) {
    const raven_option *option = find_option(host, key);
    return option ? option->values[option->selected] : NULL;
}

int raven_frontend_set_option(raven_frontend *host, const char *key, const char *value) {
    raven_option *option = find_option(host, key);
    size_t index;
    if (!option || !raven_options_find_value(option, value, &index)) {
        set_error(host, option ? "Value not offered by this core option" : "Unknown core option");
        return 0;
    }
    if (option->selected != index) {
        option->selected = index;
        host->options_updated = 1;
    }
    return 1;
}

const char *raven_frontend_take_message(raven_frontend *host) {
    if (!host || !host->message_pending) return NULL;
    host->message_pending = 0;
    return host->message;
}

const char *raven_frontend_last_error(const raven_frontend *host) {
    return host ? host->error : "NULL frontend";
}
