package com.ravenemu.app.ui.player;

import android.graphics.Bitmap;
import com.ravenemu.app.bridge.NativeBridge;
import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.platform.PictureGallery;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The game menu's « Capture d'écran », as in the beta: the game's picture, its
 * colours and corrections included, without shader nor brightness, enlarged
 * without blur: at its own size, a gallery would stretch and smooth it. */
final class PlayerScreenshots {
    /** How much a pixel grows, as far as the picture stays within the edges. */
    private static final int SCALE = 4, MAX_WIDTH = 1280, MAX_HEIGHT = 1536;
    private static final int MAX_NAME = 80;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH.mm.ss", Locale.ROOT);
    private final PlayerActivity activity;

    PlayerScreenshots(PlayerActivity activity) {
        this.activity = activity;
    }

    /** UI thread: takes the picture shown, then tells where it went. */
    void take() {
        final RomLibrary.Entry game = activity.activeEntry;
        if (game == null || activity.disposed.get()) return;
        final String name = fileName(RomLibrary.displayTitle(game.title), LocalDateTime.now());
        // RavenN64's frames, of any size, fill a television.
        final boolean television = "n64".equals(game.system);
        activity.queueCore(() -> {
            final int[] frame = NativeBridge.capturePicture();
            activity.submitIo(() -> activity.postStatus(save(frame, television, name)));
        });
    }

    /** IO thread: what to tell the player. */
    private String save(int[] frame, boolean television, String name) {
        try {
            Bitmap picture = picture(frame, television);
            try {
                return "Capture enregistrée dans " + PictureGallery.save(activity.getApplicationContext(), picture, name);
            } finally { picture.recycle(); }
        } catch (IOException | RuntimeException failure) {
            return "Capture impossible : " + (failure.getMessage() == null ? "erreur inconnue" : failure.getMessage());
        }
    }

    /** NativeBridge.capturePicture's frame, enlarged. */
    static Bitmap picture(int[] frame, boolean television) throws IOException {
        if (frame == null) throw new IOException("aucune image à l'écran");
        if (frame.length < 3 || frame[0] <= 0 || frame[1] <= 0 || frame.length - 2L != (long) frame[0] * frame[1])
            throw new IOException("image illisible");
        final int width = frame[0], height = frame[1];
        final int scale = Math.max(1, Math.min(SCALE, Math.min(MAX_WIDTH / width, MAX_HEIGHT / height)));
        final int shownHeight = height * scale;
        final int shownWidth = television ? Math.round(shownHeight * 4 / 3f) : width * scale;
        Bitmap drawn = Bitmap.createBitmap(frame, 2, width, width, height, Bitmap.Config.ARGB_8888);
        // A television's pixels are not square: smoothed, or they would be uneven.
        Bitmap enlarged = Bitmap.createScaledBitmap(drawn, shownWidth, shownHeight, television);
        if (enlarged != drawn) drawn.recycle();
        return enlarged;
    }

    /** « Pokémon Émeraude 2026-10-24 22.10.05.png », without the characters a
     * file system refuses. */
    static String fileName(String game, LocalDateTime at) {
        StringBuilder name = new StringBuilder();
        for (char letter : game.toCharArray())
            name.append(letter < 32 || "\\/:*?\"<>|".indexOf(letter) >= 0 ? ' ' : letter);
        String clean = name.toString().trim();
        if (clean.length() > MAX_NAME) {
            // Never half of a letter written on two.
            clean = clean.substring(0, clean.offsetByCodePoints(0, clean.codePointCount(0, MAX_NAME))).trim();
        }
        return (clean.isEmpty() ? "RavenEmu" : clean) + " " + STAMP.format(at) + ".png";
    }
}
