#include <jni.h>
#include <ravenemu/frontend.h>
#include "bridge_internal.h"

#include <stdlib.h>

/* The game's battery SRAM, for its save file: read and restored through the
 * player's session (bridge.c), on the emulation thread like every core call. */

/* A limit on JNI allocations; a Libretro save RAM size is untrusted. */
#define MAX_BATTERY_BYTES (1024u * 1024u)

static jbyteArray read_battery(JNIEnv *env, unsigned player) {
    raven_frontend *session = raven_bridge_session();
    size_t size = raven_frontend_player_battery_size(session, player);
    if (!size || size > MAX_BATTERY_BYTES) return NULL;
    void *temp = malloc(size);
    if (!temp) return NULL;
    if (!raven_frontend_read_player_battery(session, player, temp, size)) {
        free(temp);
        return NULL;
    }
    jbyteArray bytes = (*env)->NewByteArray(env, (jsize)size);
    if (bytes) (*env)->SetByteArrayRegion(env, bytes, 0, (jsize)size, (const jbyte *)temp);
    free(temp);
    return bytes;
}

static jboolean write_battery(JNIEnv *env, unsigned player, jbyteArray saved) {
    raven_frontend *session = raven_bridge_session();
    if (!saved) return JNI_FALSE;
    jsize size = (*env)->GetArrayLength(env, saved);
    if (size <= 0 || (size_t)size > MAX_BATTERY_BYTES ||
        (size_t)size != raven_frontend_player_battery_size(session, player)) return JNI_FALSE;
    jbyte *bytes = (*env)->GetByteArrayElements(env, saved, NULL);
    if (!bytes) return JNI_FALSE;
    int restored = raven_frontend_restore_player_battery(session, player, bytes, (size_t)size);
    (*env)->ReleaseByteArrayElements(env, saved, bytes, JNI_ABORT);
    return restored ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_com_ravenemu_app_bridge_NativeBridge_saveBattery(JNIEnv *env, jclass clazz) {
    (void)clazz;
    return read_battery(env, 0);
}

JNIEXPORT jboolean JNICALL
Java_com_ravenemu_app_bridge_NativeBridge_restoreBattery(
    JNIEnv *env, jclass clazz, jbyteArray saved) {
    (void)clazz;
    return write_battery(env, 0, saved);
}

/* Linked games: each player's SRAM, for its own game's save file. */
JNIEXPORT jbyteArray JNICALL
Java_com_ravenemu_app_bridge_NativeBridge_savePlayerBattery(JNIEnv *env, jclass clazz, jint player) {
    (void)clazz;
    return player == 0 || player == 1 ? read_battery(env, (unsigned)player) : NULL;
}

JNIEXPORT jboolean JNICALL
Java_com_ravenemu_app_bridge_NativeBridge_restorePlayerBattery(
    JNIEnv *env, jclass clazz, jint player, jbyteArray saved) {
    (void)clazz;
    return player == 0 || player == 1 ? write_battery(env, (unsigned)player, saved) : JNI_FALSE;
}
