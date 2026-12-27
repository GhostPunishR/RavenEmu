#include "n64_game.h"

#include <ravenemu/achievements.h>
#include <ravenemu/frontend.h>
#include <rc_consoles.h>
#include <rc_hash.h>

#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

/* RetroAchievements end to end against a fake service: canned answers in the
 * formats of the pinned rcheevos, and RavenCore's real Game Boy core running
 * a ROM built here that counts frames in WRAM ($C001), which the achievement
 * watches through the core's memory map. The same for RavenCore's Nintendo DS
 * and Nintendo 64 cores, with a game read from its file. No account, network,
 * game or BIOS. */
#define CHECK(c) do { if (!(c)) { \
    fprintf(stderr, "%s:%d: %s\n", __FILE__, __LINE__, #c); exit(1); \
} } while (0)

#define LOGIN_OK "{\"Success\":true,\"User\":\"SyntheticUser\",\"Token\":\"SyntheticToken\"," \
                 "\"Score\":1,\"SoftcoreScore\":2,\"Messages\":0}"
#define GAME_SETS "{\"Success\":true,\"GameId\":1234,\"Title\":\"Synthetic game\",\"ConsoleId\":4," \
    "\"ImageIconUrl\":\"https://media.retroachievements.org/Images/000001.png\",\"RichPresenceGameId\":1234," \
    "\"RichPresencePatch\":\"\",\"Sets\":[{\"AchievementSetId\":1111,\"GameId\":1234,\"Title\":null," \
    "\"Type\":\"core\",\"ImageIconUrl\":\"https://media.retroachievements.org/Images/000001.png\"," \
    "\"Achievements\":[{\"ID\":5501,\"Title\":\"Sixty frames\",\"Description\":\"Count to sixty\"," \
    "\"Flags\":3,\"Points\":5,\"MemAddr\":\"0xHc001=60\",\"Author\":\"Test\",\"BadgeName\":\"00234\"," \
    "\"Created\":1367266583,\"Modified\":1376929305}],\"Leaderboards\":[]}]}"
#define AWARD_LAST "{\"Success\":true,\"Score\":1,\"SoftcoreScore\":7,\"AchievementID\":5501," \
                   "\"AchievementsRemaining\":0}"

/* The same set with a leaderboard that never starts, and its scores. */
#define GAME_SETS_BOARD "{\"Success\":true,\"GameId\":1234,\"Title\":\"Synthetic game\",\"ConsoleId\":4," \
    "\"ImageIconUrl\":\"https://media.retroachievements.org/Images/000001.png\",\"RichPresenceGameId\":1234," \
    "\"RichPresencePatch\":\"\",\"Sets\":[{\"AchievementSetId\":1111,\"GameId\":1234,\"Title\":null," \
    "\"Type\":\"core\",\"ImageIconUrl\":\"https://media.retroachievements.org/Images/000001.png\"," \
    "\"Achievements\":[{\"ID\":5501,\"Title\":\"Sixty frames\",\"Description\":\"Count to sixty\"," \
    "\"Flags\":3,\"Points\":5,\"MemAddr\":\"0xHc001=60\",\"Author\":\"Test\",\"BadgeName\":\"00234\"," \
    "\"Created\":1367266583,\"Modified\":1376929305}],\"Leaderboards\":[{\"ID\":4401,\"Title\":\"Course\"," \
    "\"Description\":\"Le plus haut\",\"Mem\":\"STA:0=1::CAN:0=1::SUB:0=1::VAL:0xHc001\",\"Format\":\"SCORE\"," \
    "\"LowerIsBetter\":false,\"Hidden\":false}]}]}"
#define SCORES "{\"Success\":true,\"LeaderboardData\":{\"LBID\":4401,\"LBFormat\":\"SCORE\",\"LowerIsBetter\":0," \
    "\"LBTitle\":\"Course\",\"LBDesc\":\"Le plus haut\",\"LBMem\":\"STA:0=1::CAN:0=1::SUB:0=1::VAL:0xHc001\"," \
    "\"GameID\":1234,\"LBAuthor\":\"Test\",\"LBCreated\":\"2013-10-20 22:12:21\"," \
    "\"LBUpdated\":\"2013-10-20 22:12:21\",\"Entries\":[{\"User\":\"Corbeau\",\"Rank\":1,\"Index\":1," \
    "\"Score\":120,\"DateSubmitted\":1615654895},{\"User\":\"SyntheticUser\",\"Rank\":2,\"Index\":2," \
    "\"Score\":60,\"DateSubmitted\":1615634566}],\"TotalEntries\":2}}"

/* A measured achievement, which shows its progress as $C001 counts, and a
 * challenge, primed while $C001 is below 200 and never won (it would need 255). */
#define GAME_SETS_INDICATORS "{\"Success\":true,\"GameId\":1234,\"Title\":\"Synthetic game\",\"ConsoleId\":4," \
    "\"ImageIconUrl\":\"https://media.retroachievements.org/Images/000001.png\",\"RichPresenceGameId\":1234," \
    "\"RichPresencePatch\":\"\",\"Sets\":[{\"AchievementSetId\":1111,\"GameId\":1234,\"Title\":null," \
    "\"Type\":\"core\",\"ImageIconUrl\":\"https://media.retroachievements.org/Images/000001.png\"," \
    "\"Achievements\":[{\"ID\":5502,\"Title\":\"Count far\",\"Description\":\"Count to 250\"," \
    "\"Flags\":3,\"Points\":5,\"MemAddr\":\"M:0xHc001=250\",\"Author\":\"Test\",\"BadgeName\":\"00235\"," \
    "\"Created\":1367266583,\"Modified\":1376929305},{\"ID\":5503,\"Title\":\"Never\",\"Description\":\"Primed\"," \
    "\"Flags\":3,\"Points\":5,\"MemAddr\":\"0xHc001<200_T:0xHc001=255\",\"Author\":\"Test\"," \
    "\"BadgeName\":\"00236\",\"Created\":1367266583,\"Modified\":1376929305}],\"Leaderboards\":[]}]}"

/* A DS game's set: its counter is the first byte of main RAM's second
 * mebibyte (0x02100000), RetroAchievements' $100000. */
#define NDS_SETS "{\"Success\":true,\"GameId\":4321,\"Title\":\"Synthetic DS game\",\"ConsoleId\":18," \
    "\"ImageIconUrl\":\"https://media.retroachievements.org/Images/000002.png\",\"RichPresenceGameId\":4321," \
    "\"RichPresencePatch\":\"\",\"Sets\":[{\"AchievementSetId\":2222,\"GameId\":4321,\"Title\":null," \
    "\"Type\":\"core\",\"ImageIconUrl\":\"https://media.retroachievements.org/Images/000002.png\"," \
    "\"Achievements\":[{\"ID\":6601,\"Title\":\"Sixty screens\",\"Description\":\"Count to sixty\"," \
    "\"Flags\":3,\"Points\":10,\"MemAddr\":\"0xH100000=60\",\"Author\":\"Test\",\"BadgeName\":\"00237\"," \
    "\"Created\":1367266583,\"Modified\":1376929305}],\"Leaderboards\":[]}]}"

/* A Nintendo 64 game's: n64_game.h counts its frames there. */
#define N64_SETS "{\"Success\":true,\"GameId\":6464,\"Title\":\"Synthetic N64 game\",\"ConsoleId\":2," \
    "\"ImageIconUrl\":\"https://media.retroachievements.org/Images/000003.png\",\"RichPresenceGameId\":6464," \
    "\"RichPresencePatch\":\"\",\"Sets\":[{\"AchievementSetId\":3333,\"GameId\":6464,\"Title\":null," \
    "\"Type\":\"core\",\"ImageIconUrl\":\"https://media.retroachievements.org/Images/000003.png\"," \
    "\"Achievements\":[{\"ID\":7701,\"Title\":\"Sixty fields\",\"Description\":\"Count to sixty\"," \
    "\"Flags\":3,\"Points\":10,\"MemAddr\":\"0xH180000=60\",\"Author\":\"Test\",\"BadgeName\":\"00238\"," \
    "\"Created\":1367266583,\"Modified\":1376929305}],\"Leaderboards\":[]}]}"

static const char *gb_core, *nds_core, *n64_core;
static unsigned char rom[32 * 1024];

/* No mapper: waits for line 144 (vertical blank), adds one to $C001, waits
 * for the line to pass, again. One count per frame. */
static void make_counter_rom(void) {
    memset(rom, 0, sizeof(rom));
    const unsigned char entry[] = {0x00, 0xc3, 0x50, 0x01};  /* nop; jp $0150 */
    memcpy(rom + 0x100, entry, sizeof(entry));
    memcpy(rom + 0x134, "RAVENCOUNT", 10);
    const unsigned char code[] = {
        0xf0, 0x44, 0xfe, 0x90, 0x20, 0xfa,  /* loop: ldh a,($44); cp 144; jr nz,loop */
        0x21, 0x01, 0xc0, 0x34,              /* ld hl,$c001; inc (hl) */
        0xf0, 0x44, 0xfe, 0x90, 0x28, 0xfa,  /* wait: ldh a,($44); cp 144; jr z,wait */
        0x18, 0xee,                          /* jr loop */
    };
    memcpy(rom + 0x150, code, sizeof(code));
    unsigned char checksum = 0;
    for (size_t i = 0x134; i <= 0x14c; ++i) checksum = (unsigned char)(checksum - rom[i] - 1);
    rom[0x14d] = checksum;
}

static void put32(uint8_t *at, uint32_t value) {
    for (int byte = 0; byte < 4; ++byte) at[byte] = (uint8_t)(value >> (8 * byte));
}

/* GBATEK's CRC16 of the DS header: from 0xFFFF, the reflected polynomial 0xA001. */
static uint16_t crc16(const uint8_t *data, size_t size) {
    uint16_t crc = 0xffff;
    for (size_t at = 0; at < size; ++at) {
        crc ^= data[at];
        for (int bit = 0; bit < 8; ++bit) crc = (crc & 1) ? (uint16_t)((crc >> 1) ^ 0xa001) : (uint16_t)(crc >> 1);
    }
    return crc;
}

/* A 4 KiB DS game (GBATEK's header, no secure area). The ARM9 waits for
 * line 192 (VCOUNT, vertical blank), adds one to the byte at 0x02100000,
 * waits for the line to pass, again: one count per frame. The ARM7 waits. */
static void make_counter_nds(uint8_t game[4096]) {
    static const uint32_t arm9[] = {
        0xe3a00301,  /* mov r0, #0x04000000 */
        0xe3a02621,  /* mov r2, #0x02100000 */
        0xe1d010b6,  /* loop: ldrh r1, [r0, #6] */
        0xe35100c0,  /* cmp r1, #192 */
        0x1afffffc,  /* bne loop */
        0xe5d23000,  /* ldrb r3, [r2] */
        0xe2833001,  /* add r3, r3, #1 */
        0xe5c23000,  /* strb r3, [r2] */
        0xe1d010b6,  /* wait: ldrh r1, [r0, #6] */
        0xe35100c0,  /* cmp r1, #192 */
        0x0afffffc,  /* beq wait */
        0xeafffff5,  /* b loop */
    };
    memset(game, 0, 4096);
    memcpy(game, "RAVENCOUNT", 10);
    memcpy(game + 0x0c, "####", 4);
    put32(game + 0x20, 0x200);  /* ARM9: offset, entry, address, size */
    put32(game + 0x24, 0x02000000);
    put32(game + 0x28, 0x02000000);
    put32(game + 0x2c, sizeof(arm9));
    put32(game + 0x30, 0x400);  /* ARM7 */
    put32(game + 0x34, 0x02380000);
    put32(game + 0x38, 0x02380000);
    put32(game + 0x3c, 4);
    for (size_t word = 0; word < sizeof(arm9) / sizeof(arm9[0]); ++word) put32(game + 0x200 + 4 * word, arm9[word]);
    put32(game + 0x400, 0xeafffffe);  /* b . */
    const uint16_t crc = crc16(game, 0x15e);
    game[0x15e] = (uint8_t)crc;
    game[0x15f] = (uint8_t)(crc >> 8);
}

/* Answers the oldest request; returns its POST data (copied). */
static char last_post[2048];
static const char *answer(raven_achievements *a, const char *body, int status) {
    raven_achievements_request request;
    CHECK(raven_achievements_next_request(a, &request));
    CHECK(strstr(request.url, "/dorequest.php") != NULL);
    snprintf(last_post, sizeof(last_post), "%s", request.post_data);
    raven_achievements_respond(a, request.id, body, body ? strlen(body) : 0, status);
    return last_post;
}

/* Answers until no request waits: the game's sets, then plain successes.
 * Memory is read on the emulation thread only, so rcheevos activates the
 * game at the next frame: one is run. */
static void answer_game(raven_frontend *host, raven_achievements *a, const char *sets) {
    raven_achievements_request request;
    while (raven_achievements_next_request(a, &request)) {
        const char *body = strncmp(request.post_data, "r=achievementsets", 17) == 0 ? sets : "{\"Success\":true}";
        raven_achievements_respond(a, request.id, body, strlen(body), 200);
    }
    CHECK(raven_frontend_run_frame(host));
    raven_achievements_frame(a);
}

/* The next event of this kind, skipping the others; 0 when none came. */
static int take(raven_achievements *a, const char *kind, raven_achievements_event *out) {
    raven_achievements_event event;
    while (raven_achievements_next_event(a, &event))
        if (strcmp(event.kind, kind) == 0) { *out = event; return 1; }
    return 0;
}

static void login(raven_achievements *a) {
    raven_achievements_login_password(a, "SyntheticUser", "SyntheticPassword");
    const char *post = answer(a, LOGIN_OK, 200);
    CHECK(strstr(post, "r=login2") && strstr(post, "u=SyntheticUser") && strstr(post, "p=SyntheticPassword"));
    raven_achievements_event event;
    CHECK(take(a, "login", &event));
    CHECK(strcmp(event.title, "SyntheticUser") == 0 && strcmp(event.extra, "SyntheticToken") == 0);
}

static raven_frontend *open_game(void) {
    raven_frontend *host = raven_frontend_create();
    CHECK(host && raven_frontend_open_core(host, gb_core, ".", "."));
    CHECK(raven_frontend_load_rom(host, rom, sizeof(rom), "ravencount.gb"));
    return host;
}

static void logins_say_why_they_fail(void) {
    raven_achievements *a = raven_achievements_create(NULL, NULL);
    CHECK(a);
    raven_achievements_event event;
    raven_achievements_login_password(a, "SyntheticUser", "WrongPassword");
    answer(a, "{\"Success\":false,\"Error\":\"Invalid User/Password combination.\\nPlease try again\","
              "\"Code\":\"invalid_credentials\",\"Status\":401}", 401);
    CHECK(take(a, "login_error", &event));
    CHECK(strcmp(event.extra, "refused") == 0);
    CHECK(strcmp(event.title, "Invalid User/Password combination. Please try again") == 0);
    /* No answer at all: the network, not the password. */
    raven_achievements_login_password(a, "SyntheticUser", "SyntheticPassword");
    answer(a, "", -2);
    CHECK(take(a, "login_error", &event) && strcmp(event.extra, "offline") == 0);
    /* A token from an earlier session. */
    raven_achievements_login_token(a, "SyntheticUser", "SyntheticToken");
    const char *post = answer(a, LOGIN_OK, 200);
    CHECK(strstr(post, "t=SyntheticToken") != NULL);
    CHECK(take(a, "login", &event));
    raven_achievements_summary summary;
    raven_achievements_get_summary(a, &summary);
    CHECK(strcmp(summary.user, "SyntheticUser") == 0 && summary.score == 1 && summary.softcore_score == 2);
    CHECK(strcmp(summary.game_title, "") == 0 && summary.total == 0);
    /* Unknown ids and empty calls change nothing. */
    raven_achievements_respond(a, 9999, "{}", 2, 200);
    CHECK(!raven_achievements_next_request(a, &(raven_achievements_request){0}));
    raven_achievements_destroy(a);
    raven_achievements_destroy(NULL);
    raven_achievements_frame(NULL);
}

/* Plays until the award is asked for; returns the frame, 0 if it never was. */
static unsigned play_until_award(raven_frontend *host, raven_achievements *a, unsigned limit) {
    raven_achievements_request request;
    for (unsigned frame = 1; frame <= limit; ++frame) {
        CHECK(raven_frontend_run_frame(host));
        raven_achievements_frame(a);
        if (raven_achievements_next_request(a, &request)) {
            CHECK(strncmp(request.post_data, "r=awardachievement", 18) == 0);
            snprintf(last_post, sizeof(last_post), "%s", request.post_data);
            raven_achievements_respond(a, request.id, AWARD_LAST, strlen(AWARD_LAST), 200);
            return frame;
        }
    }
    return 0;
}

static void an_achievement_unlocks_from_ravencore_memory(int hardcore) {
    raven_frontend *host = open_game();
    raven_achievements *a = raven_achievements_create(host, NULL);
    CHECK(a);
    raven_achievements_set_hardcore(a, hardcore);
    CHECK(raven_achievements_hardcore(a) == hardcore);
    login(a);
    /* As the Android bridge does: a copy, wiped and freed on return (the
     * console being known, the ROM is hashed during the call). */
    unsigned char *copy = (unsigned char *)malloc(sizeof(rom));
    CHECK(copy);
    memcpy(copy, rom, sizeof(rom));
    raven_achievements_load_game(a, RAVEN_ACHIEVEMENTS_CONSOLE_GAMEBOY, copy, sizeof(rom));
    memset(copy, 0xff, sizeof(rom));
    free(copy);
    answer_game(host, a, GAME_SETS);
    raven_achievements_event event;
    CHECK(take(a, "game", &event));
    CHECK(strcmp(event.title, "Synthetic game") == 0 && strcmp(event.detail, "1") == 0);
    CHECK(strcmp(event.id, "1234") == 0 && strstr(event.image, "000001.png") != NULL);
    /* $C001 counts frames from the boot: sixty comes within the first few
     * hundred, whatever the WRAM held. */
    const unsigned frame = play_until_award(host, a, 400);
    CHECK(frame > 0);
    CHECK(strstr(last_post, "a=5501") != NULL);
    CHECK(strstr(last_post, hardcore ? "h=1" : "h=0") != NULL);
    CHECK(take(a, "achievement", &event));
    CHECK(strcmp(event.title, "Sixty frames") == 0 && strcmp(event.detail, "Count to sixty") == 0);
    CHECK(strcmp(event.extra, "5") == 0 && strcmp(event.id, "5501") == 0 && strstr(event.image, "00234") != NULL);
    /* The last one: the game is complete, or mastered in Hardcore. */
    CHECK(raven_frontend_run_frame(host));
    raven_achievements_frame(a);
    CHECK(take(a, hardcore ? "mastered" : "completed", &event));
    CHECK(strcmp(event.title, "Synthetic game") == 0 && strcmp(event.detail, "1") == 0 && strcmp(event.extra, "1") == 0);
    raven_achievements_summary summary;
    raven_achievements_get_summary(a, &summary);
    CHECK(summary.game_id == 1234 && summary.unlocked == 1 && summary.total == 1 && summary.points_unlocked == 5);
    CHECK(strcmp(summary.game_title, "Synthetic game") == 0);
    /* Leaving the game forgets it. */
    raven_achievements_unload_game(a);
    raven_achievements_get_summary(a, &summary);
    CHECK(summary.game_id == 0 && strcmp(summary.game_title, "") == 0);
    raven_achievements_destroy(a);
    raven_frontend_destroy(host);
}

static void hardcore_turned_on_in_game_asks_for_a_reset(void) {
    raven_frontend *host = open_game();
    raven_achievements *a = raven_achievements_create(host, NULL);
    login(a);
    raven_achievements_load_game(a, RAVEN_ACHIEVEMENTS_CONSOLE_GAMEBOY, rom, sizeof(rom));
    answer_game(host, a, GAME_SETS);
    for (int i = 0; i < 3; ++i) {
        CHECK(raven_frontend_run_frame(host));
        raven_achievements_frame(a);
    }
    raven_achievements_set_hardcore(a, 1);
    raven_achievements_event event;
    CHECK(take(a, "hardcore_reset", &event));
    /* The console restarts in place, then the achievements with it. */
    CHECK(raven_frontend_reset(host) == 1 && raven_frontend_reset(NULL) == 0);
    raven_achievements_reset(a);
    CHECK(raven_frontend_run_frame(host));
    raven_achievements_frame(a);
    raven_achievements_destroy(a);
    raven_frontend_destroy(host);
}

/* As the Android player does: the stored token's login and the game asked
 * at once; the game's sets wait for the login. */
static void the_game_waits_for_the_token_login(void) {
    raven_frontend *host = open_game();
    raven_achievements *a = raven_achievements_create(host, NULL);
    raven_achievements_login_token(a, "SyntheticUser", "SyntheticToken");
    raven_achievements_load_game(a, RAVEN_ACHIEVEMENTS_CONSOLE_GAMEBOY, rom, sizeof(rom));
    const char *post = answer(a, LOGIN_OK, 200);
    CHECK(strstr(post, "r=login2") != NULL && strstr(post, "t=SyntheticToken") != NULL);
    raven_achievements_event event;
    CHECK(take(a, "login", &event));
    answer_game(host, a, GAME_SETS);
    CHECK(take(a, "game", &event) && strcmp(event.title, "Synthetic game") == 0);
    /* A state loaded: the achievements start over, the game stays. */
    raven_achievements_reset(a);
    raven_achievements_summary summary;
    raven_achievements_get_summary(a, &summary);
    CHECK(summary.game_id == 1234 && summary.total == 1);
    raven_achievements_destroy(a);
    raven_frontend_destroy(host);
}

/* What the game menu lists: the achievements, the leaderboards and their
 * scores, the best or around the player; a query replaced is dropped. */
static void the_lists_follow_the_game_and_its_scores(void) {
    raven_frontend *host = open_game();
    raven_achievements *a = raven_achievements_create(host, NULL);
    const raven_achievements_entry *entries;
    const raven_achievements_board *boards;
    const raven_achievements_score *scores;
    CHECK(raven_achievements_entries(a, &entries) == 0 && raven_achievements_boards(a, &boards) == 0);
    login(a);
    raven_achievements_load_game(a, RAVEN_ACHIEVEMENTS_CONSOLE_GAMEBOY, rom, sizeof(rom));
    answer_game(host, a, GAME_SETS_BOARD);
    raven_achievements_event event;
    CHECK(take(a, "game", &event));
    CHECK(raven_achievements_entries(a, &entries) == 1);
    CHECK(entries[0].id == 5501 && entries[0].points == 5 && strcmp(entries[0].title, "Sixty frames") == 0);
    CHECK(strcmp(entries[0].description, "Count to sixty") == 0 && strstr(entries[0].badge, "00234_lock") != NULL);
    CHECK(entries[0].state == 1 && entries[0].unlocked_at == 0);
    CHECK(raven_achievements_boards(a, &boards) == 1);
    CHECK(boards[0].id == 4401 && strcmp(boards[0].title, "Course") == 0 && !boards[0].lower_is_better);
    /* The best scores, then around the player; the first query is replaced. */
    raven_achievements_fetch_scores(a, 4401, 0);
    raven_achievements_fetch_scores(a, 4401, 1);
    raven_achievements_request first, second;
    CHECK(raven_achievements_next_request(a, &first) && strstr(first.post_data, "r=lbinfo") != NULL);
    CHECK(raven_achievements_next_request(a, &second) && strstr(second.post_data, "r=lbinfo") != NULL);
    raven_achievements_respond(a, first.id, SCORES, strlen(SCORES), 200);
    CHECK(!take(a, "scores", &event));
    raven_achievements_respond(a, second.id, SCORES, strlen(SCORES), 200);
    CHECK(take(a, "scores", &event) && strcmp(event.detail, "2") == 0 && strcmp(event.extra, "around") == 0);
    CHECK(strcmp(event.id, "4401") == 0);
    uint32_t board = 0, total = 0;
    int around = 0;
    CHECK(raven_achievements_scores(a, &board, &total, &around, &scores) == 2);
    CHECK(board == 4401 && total == 2 && around == 1);
    CHECK(scores[0].rank == 1 && strcmp(scores[0].user, "Corbeau") == 0 && !scores[0].is_player);
    CHECK(scores[1].rank == 2 && scores[1].is_player && strstr(scores[1].score, "60") != NULL);
    CHECK(scores[1].submitted == 1615634566);
    /* Each line carries its player's picture, from the SDK's image host. */
    CHECK(strcmp(scores[0].avatar, "https://media.retroachievements.org/UserPic/Corbeau.png") == 0);
    CHECK(strcmp(scores[1].avatar, "https://media.retroachievements.org/UserPic/SyntheticUser.png") == 0);
    /* A refusal or no answer says so; the scores read before go with the new query. */
    raven_achievements_fetch_scores(a, 4401, 0);
    answer(a, "{\"Success\":false,\"Error\":\"Unknown leaderboard\"}", 404);
    CHECK(take(a, "scores_error", &event) && event.title[0] != 0 && strcmp(event.extra, "refused") == 0);
    CHECK(strcmp(event.id, "4401") == 0 && raven_achievements_scores(a, NULL, NULL, NULL, &scores) == 0);
    raven_achievements_fetch_scores(a, 4401, 1);
    answer(a, "", -1);
    CHECK(take(a, "scores_error", &event) && strcmp(event.extra, "offline") == 0);
    raven_achievements_fetch_scores(a, 9999, 0);
    CHECK(!raven_achievements_next_request(a, &first));
    /* Unlocked: its badge in colour, its date. */
    CHECK(play_until_award(host, a, 400) > 0);
    CHECK(raven_achievements_entries(a, &entries) == 1);
    CHECK(entries[0].state == 2 && entries[0].unlocked_at > 0 && strstr(entries[0].badge, "_lock") == NULL);
    char presence[64];
    raven_achievements_rich_presence(a, presence, sizeof(presence));
    CHECK(strlen(presence) < sizeof(presence));
    /* Leaving the game empties the lists. */
    raven_achievements_unload_game(a);
    CHECK(raven_achievements_entries(a, &entries) == 0 && raven_achievements_boards(a, &boards) == 0);
    raven_achievements_rich_presence(a, presence, sizeof(presence));
    CHECK(presence[0] == 0);
    raven_achievements_destroy(a);
    raven_frontend_destroy(host);
}

static void a_service_out_of_reach_is_told_apart(void) {
    raven_frontend *host = open_game();
    raven_achievements *a = raven_achievements_create(host, NULL);
    login(a);
    raven_achievements_load_game(a, RAVEN_ACHIEVEMENTS_CONSOLE_GAMEBOY, rom, sizeof(rom));
    raven_achievements_event event;
    answer(a, "", -2);
    CHECK(take(a, "game_offline", &event));
    raven_achievements_load_game(a, RAVEN_ACHIEVEMENTS_CONSOLE_GAMEBOY, rom, sizeof(rom));
    answer(a, "{\"Success\":false,\"Error\":\"This game is\\nnot allowed\"}", 403);
    CHECK(take(a, "game_error", &event) && strcmp(event.title, "This game is not allowed") == 0);
    raven_achievements_destroy(a);
    raven_frontend_destroy(host);
}

static void closing_settles_requests_still_out(void) {
    raven_frontend *host = open_game();
    raven_achievements *a = raven_achievements_create(host, NULL);
    login(a);
    raven_achievements_load_game(a, RAVEN_ACHIEVEMENTS_CONSOLE_GAMEBOY, rom, sizeof(rom));
    /* The game's sets never answered: destroy settles them itself. */
    raven_achievements_destroy(a);
    raven_frontend_destroy(host);
    char clause[64];
    raven_achievements_user_agent_clause(clause, sizeof(clause));
    CHECK(strncmp(clause, "rcheevos/", 9) == 0);
}

/* A save state keeps how far each achievement had got (the beta did not). */
static void a_save_state_keeps_the_progress(void) {
    raven_frontend *host = open_game();
    raven_achievements *a = raven_achievements_create(host, NULL);
    CHECK(raven_achievements_progress_size(a) == 0);
    CHECK(!raven_achievements_load_progress(a, NULL, 0));  /* no game yet */
    login(a);
    raven_achievements_load_game(a, RAVEN_ACHIEVEMENTS_CONSOLE_GAMEBOY, rom, sizeof(rom));
    answer_game(host, a, GAME_SETS);
    raven_achievements_event event;
    CHECK(take(a, "game", &event));
    for (int i = 0; i < 5; ++i) {
        CHECK(raven_frontend_run_frame(host));
        raven_achievements_frame(a);
    }
    const size_t size = raven_achievements_progress_size(a);
    CHECK(size > 0);
    uint8_t *saved = (uint8_t *)malloc(size);
    CHECK(saved);
    CHECK(!raven_achievements_save_progress(a, saved, 0));
    CHECK(raven_achievements_save_progress(a, saved, size));
    /* Loaded back, as a state carries it; a state without it starts over. */
    CHECK(raven_achievements_load_progress(a, saved, size));
    CHECK(raven_achievements_load_progress(a, NULL, 0));
    uint8_t *again = (uint8_t *)malloc(size);
    CHECK(again && raven_achievements_save_progress(a, again, size));
    CHECK(raven_achievements_load_progress(a, saved, size));
    /* Unreadable bytes: refused, and every achievement starts over. */
    memset(again, 0xEE, size);
    CHECK(!raven_achievements_load_progress(a, again, size));
    free(again);
    free(saved);
    /* The achievement still unlocks after these loads. */
    CHECK(play_until_award(host, a, 400) > 0);
    raven_achievements_destroy(a);
    raven_frontend_destroy(host);
}

/* As RetroArch shows them: a challenge with the badge it is about to win, a
 * progress with the locked one; the game says how many are already won; a
 * reset hides the progress at once, naming it, where the SDK's own timer
 * names none. */
static void indicators_carry_the_badges_retroarch_shows(void) {
    raven_frontend *host = open_game();
    raven_achievements *a = raven_achievements_create(host, NULL);
    login(a);
    raven_achievements_load_game(a, RAVEN_ACHIEVEMENTS_CONSOLE_GAMEBOY, rom, sizeof(rom));
    answer_game(host, a, GAME_SETS_INDICATORS);
    raven_achievements_event event;
    CHECK(take(a, "game", &event));
    CHECK(strcmp(event.detail, "2") == 0 && strcmp(event.extra, "0") == 0);
    int progress = 0, challenge = 0;
    for (int frame = 0; frame < 300 && !(progress && challenge); ++frame) {
        CHECK(raven_frontend_run_frame(host));
        raven_achievements_frame(a);
        while (raven_achievements_next_event(a, &event)) {
            if (!progress && strcmp(event.kind, "progress_show") == 0) {
                CHECK(strcmp(event.id, "5502") == 0 && strcmp(event.title, "Count far") == 0);
                CHECK(strstr(event.image, "00235_lock") != NULL);
                CHECK(strchr(event.detail, '/') != NULL && strstr(event.detail, "/250") != NULL);
                progress = 1;
            } else if (!challenge && strcmp(event.kind, "challenge_show") == 0) {
                CHECK(strcmp(event.id, "5503") == 0);
                CHECK(strstr(event.image, "00236") != NULL && strstr(event.image, "_lock") == NULL);
                challenge = 1;
            }
        }
    }
    CHECK(progress && challenge);
    /* Within the SDK's two seconds: still shown, then reset. */
    raven_achievements_reset(a);
    int hidden = 0;
    while (raven_achievements_next_event(a, &event))
        if (strcmp(event.kind, "progress_hide") == 0) {
            CHECK(strcmp(event.id, "5502") == 0);
            hidden = 1;
        }
    CHECK(hidden);
    raven_achievements_destroy(a);
    raven_frontend_destroy(host);
}

/* A console whose games are played from their file: the game, its set, and
 * the title, id and achievement expected of it. */
typedef struct mapped_game {
    const char *core, *name, *sets, *title, *id, *achievement, *award;
    unsigned console;
    const uint8_t *bytes;
    size_t size;
} mapped_game;

/* Such a game is identified from the file the frontend mapped, never copied,
 * with the hash rcheevos gives that file by its path (as RetroArch names
 * it); its achievement then reads the console's main RAM. */
static void a_mapped_game_is_known_by_its_file_and_unlocks_from_its_ram(const mapped_game *game) {
    char file[] = "raven_mapped_XXXXXX";
    const int fd = mkstemp(file);
    CHECK(fd >= 0 && write(fd, game->bytes, game->size) == (ssize_t)game->size && close(fd) == 0);
    raven_frontend *host = raven_frontend_create();
    CHECK(host && raven_frontend_open_core(host, game->core, ".", "."));
    raven_achievements *a = raven_achievements_create(host, NULL);
    CHECK(a);
    login(a);
    raven_achievements_request request;
    /* A game copied in memory is no mapped file: nothing to identify. */
    CHECK(raven_frontend_load_rom(host, game->bytes, game->size, game->name));
    CHECK(raven_frontend_mapped_rom(host, NULL) == NULL);
    raven_achievements_load_game(a, game->console, NULL, 0);
    CHECK(!raven_achievements_next_request(a, &request));

    CHECK(raven_frontend_load_rom_file(host, file, game->name));
    size_t mapped = 0;
    CHECK(raven_frontend_mapped_rom(host, &mapped) != NULL && mapped == game->size);
    raven_achievements_load_game(a, game->console, NULL, 0);
    char hash[33], expected[40];
    CHECK(rc_hash_generate_from_file(hash, game->console, file));
    snprintf(expected, sizeof(expected), "m=%s", hash);
    CHECK(raven_achievements_next_request(a, &request));
    CHECK(strstr(request.post_data, "r=achievementsets") && strstr(request.post_data, expected));
    raven_achievements_respond(a, request.id, game->sets, strlen(game->sets), 200);
    answer_game(host, a, game->sets);
    raven_achievements_event event;
    CHECK(take(a, "game", &event));
    CHECK(strcmp(event.title, game->title) == 0 && strcmp(event.id, game->id) == 0);
    CHECK(play_until_award(host, a, 400) > 0);
    CHECK(strstr(last_post, game->award) != NULL);
    CHECK(take(a, "achievement", &event) && strcmp(event.title, game->achievement) == 0);
    raven_achievements_destroy(a);
    raven_frontend_destroy(host);
    CHECK(unlink(file) == 0);
}

static void a_ds_game_plays_from_its_file(void) {
    uint8_t bytes[4096];
    make_counter_nds(bytes);
    const mapped_game game = {nds_core, "ravencount.nds", NDS_SETS, "Synthetic DS game", "4321", "Sixty screens",
        "a=6601", RAVEN_ACHIEVEMENTS_CONSOLE_NINTENDO_DS, bytes, sizeof(bytes)};
    a_mapped_game_is_known_by_its_file_and_unlocks_from_its_ram(&game);
}

/* The same Nintendo 64 game whatever its file's byte order: one hash. */
static void an_n64_game_plays_from_its_file(void) {
    uint8_t bytes[N64_GAME_BYTES], swapped[N64_GAME_BYTES];
    n64_make_game(bytes);
    for (size_t at = 0; at < sizeof(bytes); ++at) swapped[at] = bytes[at ^ 1];  /* .v64 */
    char one[33], other[33];
    CHECK(rc_hash_generate_from_buffer(one, RC_CONSOLE_NINTENDO_64, bytes, sizeof(bytes)));
    CHECK(rc_hash_generate_from_buffer(other, RC_CONSOLE_NINTENDO_64, swapped, sizeof(swapped)));
    CHECK(strcmp(one, other) == 0);
    const mapped_game game = {n64_core, "ravencount.v64", N64_SETS, "Synthetic N64 game", "6464", "Sixty fields",
        "a=7701", RAVEN_ACHIEVEMENTS_CONSOLE_NINTENDO_64, swapped, sizeof(swapped)};
    a_mapped_game_is_known_by_its_file_and_unlocks_from_its_ram(&game);
}

int main(int argc, char **argv) {
    if (argc != 4) {
        fprintf(stderr, "usage: %s ravenemu_gbc_libretro ravenemu_nds_libretro ravenemu_n64_libretro\n", argv[0]);
        return 2;
    }
    gb_core = argv[1];
    nds_core = argv[2];
    n64_core = argv[3];
    make_counter_rom();
    logins_say_why_they_fail();
    an_achievement_unlocks_from_ravencore_memory(0);
    an_achievement_unlocks_from_ravencore_memory(1);
    hardcore_turned_on_in_game_asks_for_a_reset();
    the_game_waits_for_the_token_login();
    the_lists_follow_the_game_and_its_scores();
    a_service_out_of_reach_is_told_apart();
    closing_settles_requests_still_out();
    a_save_state_keeps_the_progress();
    indicators_carry_the_badges_retroarch_shows();
    a_ds_game_plays_from_its_file();
    an_n64_game_plays_from_its_file();
    puts("Achievements: 12 scenarios passed");
    return 0;
}
