#ifndef RAVEN_TEST_N64_GAME_H
#define RAVEN_TEST_N64_GAME_H

/* A Nintendo 64 game made here, 8 KiB in the console's byte order: once a
 * frame, it counts the frame in the byte 0x80180003 (RetroAchievements'
 * $180000) and shows what the first controller answers. Its first pixel is
 * the buttons then the stick's X (0xBBBBXX), its second the stick's X and Y
 * (0xXXYY00), its third the count; the fourth stays black. The picture has
 * 320 points across, 640 while Start is held.
 * The program is ours and starts in place of the console's boot code. */
#include <stdint.h>
#include <string.h>

#define N64_GAME_BYTES 8192u

enum n64_register { N64_ZERO, N64_VIDEO, N64_PIXELS, N64_SERIAL, N64_RAM, N64_T0, N64_T1, N64_COUNT };

typedef struct n64_program {
    uint8_t *game;
    size_t at;
} n64_program;

static inline void n64_put32(uint8_t *at, uint32_t value) {
    for (int byte = 0; byte < 4; ++byte) at[byte] = (uint8_t)(value >> (24 - 8 * byte));
}

static inline void n64_add(n64_program *program, uint32_t word) {
    n64_put32(program->game + program->at, word);
    program->at += 4;
}

/* An instruction with an immediate value: branches and memory included. */
static inline void n64_immediate(n64_program *program, unsigned code, unsigned rt, unsigned rs, int value) {
    n64_add(program, (code << 26) | (rs << 21) | (rt << 16) | ((uint32_t)value & 0xffffu));
}
static inline void n64_load(n64_program *program, unsigned rt, uint32_t value) {
    n64_immediate(program, 0x0f, rt, 0, (int)(value >> 16));       /* lui */
    n64_immediate(program, 0x0d, rt, rt, (int)(value & 0xffffu));  /* ori */
}
static inline void n64_store(n64_program *program, unsigned base, int offset, uint32_t value) {
    n64_load(program, N64_T0, value);
    n64_immediate(program, 0x2b, N64_T0, base, offset);  /* sw */
}
/* A branch back to `target`, its delay slot empty: beq (4) or bne (5) with zero. */
static inline void n64_branch(n64_program *program, unsigned code, unsigned rs, size_t target) {
    n64_immediate(program, code, 0, rs, (int)(((long)target - (long)program->at) / 4 - 1));
    n64_add(program, 0);
}
/* Waits for bit 0 of a status register to fall. */
static inline void n64_wait(n64_program *program, unsigned base, int offset) {
    const size_t start = program->at;
    n64_immediate(program, 0x23, N64_T0, base, offset);  /* lw */
    n64_add(program, 0);
    n64_immediate(program, 0x0c, N64_T0, N64_T0, 1);     /* andi */
    n64_branch(program, 5, N64_T0, start);
}
/* Waits for the video's half line to be under 0x100 (code 4) or not (5). */
static inline void n64_wait_line(n64_program *program, unsigned code) {
    const size_t start = program->at;
    n64_immediate(program, 0x23, N64_T0, N64_VIDEO, 0x10);
    n64_add(program, 0);
    n64_immediate(program, 0x0b, N64_T0, N64_T0, 0x100);  /* sltiu */
    n64_branch(program, code, N64_T0, start);
}

static inline void n64_show_picture(n64_program *program) {
    static const struct { int offset; uint32_t value; } screen[] = {
        {0x04, 0x00100000}, {0x08, 320}, {0x18, 525}, {0x1c, 3093}, {0x24, 0x006c02ec},
        {0x28, 0x002501ff}, {0x30, 0x200}, {0x34, 0x400}, {0x00, 0x303}};
    for (size_t i = 0; i < sizeof(screen) / sizeof(screen[0]); ++i)
        n64_store(program, N64_VIDEO, screen[i].offset, screen[i].value);
}

/* The buttons and the stick asked of the first controller, then shown. */
static inline void n64_show_controller(n64_program *program) {
    n64_store(program, N64_RAM, 0x2004, 0xffffffff);
    n64_store(program, N64_SERIAL, 0x00, 0x2000);
    n64_store(program, N64_SERIAL, 0x10, 0x1fc007c0);
    n64_wait(program, N64_SERIAL, 0x18);
    n64_store(program, N64_SERIAL, 0x00, 0x2080);
    n64_store(program, N64_SERIAL, 0x04, 0x1fc007c0);
    n64_wait(program, N64_SERIAL, 0x18);
    n64_immediate(program, 0x23, N64_T1, N64_RAM, 0x2084);
    n64_add(program, 0);
    n64_immediate(program, 0x2b, N64_T1, N64_PIXELS, 0);
    n64_add(program, (N64_T1 << 16) | (N64_T0 << 11) | (16u << 6));  /* sll t0, t1, 16 */
    n64_immediate(program, 0x2b, N64_T0, N64_PIXELS, 4);
    /* Start (bit 28) becomes 0x200 more in the horizontal scale. */
    n64_add(program, (N64_T1 << 16) | (N64_T0 << 11) | (19u << 6) | 2u);  /* srl t0, t1, 19 */
    n64_immediate(program, 0x0c, N64_T0, N64_T0, 0x200);
    n64_immediate(program, 0x09, N64_T0, N64_T0, 0x200);  /* addiu */
    n64_immediate(program, 0x2b, N64_T0, N64_VIDEO, 0x30);
}

static inline void n64_make_game(uint8_t game[N64_GAME_BYTES]) {
    memset(game, 0, N64_GAME_BYTES);
    n64_put32(game, 0x80371240);
    n64_put32(game + 0x08, 0x80000400);
    memcpy(game + 0x20, "RAVEN CONTROLLER 64 ", 20);
    memcpy(game + 0x3b, "NRCE", 4);  /* the last letter: a 60 Hz television */
    n64_program program = {game, 0x40};
    n64_load(&program, N64_VIDEO, 0xa4400000);
    n64_load(&program, N64_PIXELS, 0xa0100000);
    n64_load(&program, N64_SERIAL, 0xa4800000);
    n64_load(&program, N64_RAM, 0xa0000000);
    n64_load(&program, N64_COUNT, 0xa0180000);
    n64_show_picture(&program);
    n64_store(&program, N64_RAM, 0x2000, 0xff010401);  /* one byte sent, four back: read the pad */
    n64_store(&program, N64_RAM, 0x2008, 0xfe000000);
    n64_store(&program, N64_RAM, 0x203c, 1);
    const size_t loop = program.at;
    n64_wait_line(&program, 5);
    n64_immediate(&program, 0x23, N64_T0, N64_COUNT, 0);
    n64_add(&program, 0);
    n64_immediate(&program, 0x09, N64_T0, N64_T0, 1);
    n64_immediate(&program, 0x2b, N64_T0, N64_COUNT, 0);
    n64_add(&program, (N64_T0 << 16) | (N64_T0 << 11) | (8u << 6));  /* sll t0, t0, 8 */
    n64_immediate(&program, 0x2b, N64_T0, N64_PIXELS, 8);
    n64_show_controller(&program);
    n64_wait_line(&program, 4);
    n64_branch(&program, 4, N64_ZERO, loop);
}

#endif
