#ifndef RAVENEMU_LIBRETRO_HOST_H
#define RAVENEMU_LIBRETRO_HOST_H

/* The Libretro host's own state, shared by its source files only
 * (libretro_host.c, preemptive_frames.c): never the application's API. */
#include <ravenemu/frontend.h>
#include <libretro.h>
#include "core_options.h"

#include <stddef.h>
#include <stdint.h>

typedef struct raven_core_api {
    unsigned (*api_version)(void);
    void (*set_environment)(retro_environment_t);
    void (*set_video_refresh)(retro_video_refresh_t);
    void (*set_audio_sample)(retro_audio_sample_t);
    void (*set_audio_sample_batch)(retro_audio_sample_batch_t);
    void (*set_input_poll)(retro_input_poll_t);
    void (*set_input_state)(retro_input_state_t);
    void (*init)(void);
    void (*deinit)(void);
    void (*get_system_info)(struct retro_system_info *);
    void (*get_system_av_info)(struct retro_system_av_info *);
    bool (*load_game)(const struct retro_game_info *);
    /* Optional: a core without it has no subsystem (no linked games). */
    bool (*load_game_special)(unsigned, const struct retro_game_info *, size_t);
    void (*unload_game)(void);
    void (*run)(void);
    /* Optional here: a core without it cannot be restarted in place. */
    void (*reset)(void);
    /* Optional too: a core without them takes no cheats. */
    void (*cheat_reset)(void);
    void (*cheat_set)(unsigned, bool, const char *);
    void *(*get_memory_data)(unsigned);
    size_t (*get_memory_size)(unsigned);
    size_t (*serialize_size)(void);
    bool (*serialize)(void *, size_t);
    bool (*unserialize)(const void *, size_t);
} raven_core_api;

struct raven_frontend {
    void *library;
    raven_core_api api;
    raven_frontend_callbacks callbacks;
    struct retro_system_info system;
    struct retro_system_av_info av;
    char *system_directory;
    char *save_directory;
    char *rom_path;
    void *rom;
    /* A game read from a file (load_rom_file): mapped, not copied. */
    void *rom_map;
    size_t rom_map_size;
    /* Player 2's game when two are linked. */
    char *rom_path2;
    void *rom2;
    int initialized;
    int loaded;
    unsigned players;  /* 1 for a game alone, 2 linked; 0 without a game. */
    /* The core's "link" subsystem (SET_SUBSYSTEM_INFO): two games joined by
     * a cable, and the memory type of each player's battery SRAM. */
    int link_available;
    unsigned link_id;
    unsigned link_memory[2];
    unsigned pixel_format;
    raven_option_table options;
    int options_updated;  /* Reported once by GET_VARIABLE_UPDATE. */
    char message[RAVEN_FRONTEND_MESSAGE_MAX];
    int message_pending;
    unsigned message_serial;  /* Counts the messages kept: a cheat's refusal is one. */
    /* Preemptive frames (raven_frontend_set_preemptive_frames): the state
     * before each of the last `preempt_frames` frames, in a ring of slots. */
    unsigned preempt_frames;     /* The setting; kept across games. */
    unsigned preempt_valid;      /* States of the current timeline in the ring. */
    unsigned preempt_head;       /* Slot of the coming frame. */
    unsigned preempt_replayed;   /* By the last run_frame. */
    int preempt_replaying;       /* Rerunning frames: no image, no sound. */
    int preempt_ran;             /* A frame ran since the game loaded. */
    uint16_t preempt_joypad;     /* Port 0's buttons at the last frame. */
    uint64_t serialization_quirks;
    /* The core's memory map (SET_MEMORY_MAPS), copied: the achievements read
     * the game through it. Descriptors point into the core's memory. */
    struct retro_memory_map memory_map;
    struct retro_memory_descriptor *memory_descriptors;
    size_t preempt_state_size;
    unsigned char *preempt_states;
    char error[256];
};

/* Preemptive frames (preemptive_frames.c). The history is dropped whenever
 * the core's state jumps: a load, a restored state or SRAM, a pause. */
void raven_preempt_forget(raven_frontend *host);
/* The ring of states freed, and the history with it. */
void raven_preempt_free(raven_frontend *host);
/* Just before retro_run: replays the frames kept when port 0's buttons
 * changed, then keeps the state before the coming frame. */
void raven_preempt_before_frame(raven_frontend *host);

#endif
