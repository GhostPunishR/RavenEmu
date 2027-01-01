/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Copyright (C) 2026 The RetroArch team
 * Copyright (C) 2026 GhostPunishR
 * Narrow PCM16 output adapter for the AAudio subset ported in aaudio_driver.c.
 * See that file for provenance and the complete original license notice.
 */
#ifndef RAVEN_RETROARCH_AAUDIO_H
#define RAVEN_RETROARCH_AAUDIO_H

#include <stdint.h>

/* Emulation owner only; callbacks consume the queue independently. Open starts
 * PCM16 stereo at the device rate. No calls from the audio callback itself. */
int raven_aaudio_open(int *sample_rate);
/* For the streams opened next: sound kept ahead of the device, which waits
 * for it before it starts. 0 by default: the shortest queue. */
void raven_aaudio_set_reserve(unsigned milliseconds);
int raven_aaudio_running(void);
void raven_aaudio_push(int16_t left, int16_t right);
/* The device was disconnected (headphones, Bluetooth, USB): close and reopen. */
int raven_aaudio_lost(void);
/* Frames waiting in the software queue, and how many it may hold. */
void raven_aaudio_fill(uint32_t *queued, uint32_t *limit);
/* The cuts heard since the stream opened: the queue ran dry, the game being
 * late, or the device was not served in time, the phone being busy. */
uint32_t raven_aaudio_dry_count(void);
uint32_t raven_aaudio_late_count(void);
/* One burst more in the device's buffer, without a cut; 0 at its longest. */
int raven_aaudio_lengthen_device(void);
/* Room for more frames in the queue, until the stream closes. */
void raven_aaudio_lengthen_queue(uint32_t frames);
void raven_aaudio_set_running(int running);
/* Publish a consumer-owned purge without changing the stream's run state. */
void raven_aaudio_flush(void);
void raven_aaudio_close(void);

#endif
