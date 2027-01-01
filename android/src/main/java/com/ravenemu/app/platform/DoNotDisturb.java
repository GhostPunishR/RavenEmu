package com.ravenemu.app.platform;

import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import com.ravenemu.app.settings.PlaybackSettings;

/** Settings → Général → Notifications: the phone's own "Ne pas déranger" while
 * the player is on screen, so that no other app rings or draws over the game.
 * Off unless the player asks for it and gives RavenEmu that access in Android.
 * The player's exceptions (alarms, chosen callers) stay theirs, and so does a
 * "Ne pas déranger" already on. UI thread. */
public final class DoNotDisturb {
    private static final String WANTED = "notifications.quiet";
    /** RavenEmu turned it on and has not turned it off: kept for a crash. */
    private static final String HELD = "notifications.held";

    private DoNotDisturb() {}

    public static boolean wanted(Context context) { return flag(context, WANTED); }

    public static void setWanted(Context context, boolean wanted) {
        preferences(context).edit().putBoolean(WANTED, wanted).apply();
    }

    /** Android's "Accès Ne pas déranger", given in its settings. */
    public static boolean allowed(Context context) {
        return manager(context).isNotificationPolicyAccessGranted();
    }

    /** The player is on screen. */
    public static void begin(Context context) {
        if (!wanted(context) || !allowed(context) || mutesGames(context)) return;
        NotificationManager manager = manager(context);
        if (manager.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL) return;
        preferences(context).edit().putBoolean(HELD, true).apply();
        manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
    }

    /** The player left the screen, or the library opens after a crash: the
     * phone is as before. */
    public static void end(Context context) {
        if (!flag(context, HELD)) return;
        preferences(context).edit().remove(HELD).apply();
        if (!allowed(context)) return;
        NotificationManager manager = manager(context);
        // Since Android 15 this only ends RavenEmu's own rule; before, it is the
        // phone's state, left alone if the player has changed it meanwhile.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
                || manager.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
    }

    /** Since Android 9 the player's "Ne pas déranger" can silence the media
     * too, the game with them: it then stays off. */
    public static boolean mutesGames(Context context) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && allowed(context)
                && (manager(context).getNotificationPolicy().priorityCategories
                        & NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA) == 0;
    }

    private static NotificationManager manager(Context context) {
        return context.getSystemService(NotificationManager.class);
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PlaybackSettings.PREFERENCES, Context.MODE_PRIVATE);
    }

    private static boolean flag(Context context, String key) {
        return Boolean.TRUE.equals(preferences(context).getAll().get(key));
    }
}
