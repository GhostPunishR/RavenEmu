#include "libretro_host.h"

#include <stdint.h>
#include <stdlib.h>

/* Preemptive frames, RetroArch's idea written for RavenEmu: the history is
 * dropped whenever the core's state jumps (a load, a restored state or
 * SRAM, a pause) so a replay never goes back across the jump. */
void raven_preempt_forget(raven_frontend *host) {
    host->preempt_valid = 0;
    host->preempt_head = 0;
}

void raven_preempt_free(raven_frontend *host) {
    free(host->preempt_states);
    host->preempt_states = NULL;
    host->preempt_state_size = 0;
    raven_preempt_forget(host);
}

/* The ring for the current state size, allocated on first use; 0 when the
 * core cannot save its state whole, or before its first frame if it says so. */
static int preempt_prepare(raven_frontend *host) {
    /* Linked games: two consoles to replay, and two controllers; not done. */
    if (!host->preempt_frames || host->players > 1 ||
        (host->serialization_quirks & RETRO_SERIALIZATION_QUIRK_INCOMPLETE)) return 0;
    if ((host->serialization_quirks & RETRO_SERIALIZATION_QUIRK_MUST_INITIALIZE) && !host->preempt_ran)
        return 0;
    const size_t size = host->api.serialize_size();
    if (!size || size > SIZE_MAX / host->preempt_frames) return 0;
    if (host->preempt_states && size == host->preempt_state_size) return 1;
    raven_preempt_free(host);
    host->preempt_states = (unsigned char *)malloc(size * host->preempt_frames);
    if (!host->preempt_states) return 0;
    host->preempt_state_size = size;
    return 1;
}

/* The slot of the state before the frame `back` frames ago; 0 is the coming
 * frame's, which also held the oldest state until now. */
static unsigned char *preempt_slot(const raven_frontend *host, unsigned back) {
    const unsigned slot = (host->preempt_head + host->preempt_frames - back) % host->preempt_frames;
    return host->preempt_states + (size_t)slot * host->preempt_state_size;
}

/* Port 0's joypad as the core will read it this frame. */
static uint16_t preempt_joypad(const raven_frontend *host) {
    uint16_t buttons = 0;
    if (!host->callbacks.input) return 0;
    for (unsigned id = 0; id < 16; ++id)
        if (host->callbacks.input(0, RETRO_DEVICE_JOYPAD, 0, id, host->callbacks.userdata))
            buttons |= (uint16_t)(1u << id);
    return buttons;
}

/* The buttons changed: back `depth` frames, and run them again with the
 * buttons of now, silently, keeping the new timeline's states. */
static void preempt_replay(raven_frontend *host, unsigned depth) {
    if (!host->api.unserialize(preempt_slot(host, depth), host->preempt_state_size)) {
        raven_preempt_forget(host);
        return;
    }
    int kept = 1;
    host->preempt_replaying = 1;
    for (unsigned back = depth; back > 0; --back) {
        if (back < depth && kept)
            kept = host->api.serialize(preempt_slot(host, back), host->preempt_state_size);
        host->api.run();
    }
    host->preempt_replaying = 0;
    host->preempt_replayed = depth;
    if (!kept) raven_preempt_forget(host);
}

void raven_preempt_before_frame(raven_frontend *host) {
    host->preempt_replayed = 0;
    if (!preempt_prepare(host)) return;
    const uint16_t joypad = preempt_joypad(host);
    if (host->preempt_valid && joypad != host->preempt_joypad)
        preempt_replay(host, host->preempt_valid);
    host->preempt_joypad = joypad;
    if (host->api.serialize(preempt_slot(host, 0), host->preempt_state_size)) {
        host->preempt_head = (host->preempt_head + 1) % host->preempt_frames;
        if (host->preempt_valid < host->preempt_frames) ++host->preempt_valid;
    } else {
        raven_preempt_forget(host);
    }
}

int raven_frontend_set_preemptive_frames(raven_frontend *host, unsigned frames) {
    if (!host || frames > RAVEN_FRONTEND_PREEMPT_MAX) return 0;
    if (frames != host->preempt_frames) {
        raven_preempt_free(host);
        host->preempt_frames = frames;
    }
    return 1;
}

unsigned raven_frontend_preemptive_frames(const raven_frontend *host) {
    return host ? host->preempt_frames : 0;
}

unsigned raven_frontend_replayed_frames(const raven_frontend *host) {
    return host ? host->preempt_replayed : 0;
}

void raven_frontend_forget_preemption(raven_frontend *host) {
    if (host) raven_preempt_forget(host);
}
