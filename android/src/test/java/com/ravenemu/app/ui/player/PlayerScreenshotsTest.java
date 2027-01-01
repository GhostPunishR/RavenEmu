package com.ravenemu.app.ui.player;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.ravenemu.app.bridge.FakeAchievements;
import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.data.saves.SaveStorage;
import com.ravenemu.app.platform.ClearSealer;
import com.ravenemu.app.platform.FakeHttp;
import com.ravenemu.app.platform.PictureGallery;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowContentResolver;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** The game menu's « Capture d'écran »: the picture enlarged without blur, its
 * name, and the gallery, where half a picture never stays. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "en-rUS-w411dp-h786dp-mdpi",
        shadows = {QueuedGl.class, FakeNative.class, FakeAchievements.class, ClearSealer.class, FakeHttp.class})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class PlayerScreenshotsTest {
    private static final Uri PLACE = Uri.parse("content://media/external/images/media/7");
    private static final int RED = 0xffff0000, GREEN = 0xff00ff00;
    private android.app.Application app;
    private ActivityController<PlayerActivity> controller;

    /** The phone's gallery: what it was asked, in order. */
    static final class Gallery extends ContentProvider {
        final List<String> calls = new ArrayList<>();
        boolean full;

        @Override public boolean onCreate() { return true; }
        @Override public Uri insert(Uri uri, ContentValues values) {
            assertEquals(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, uri);
            calls.add("insert " + values.getAsString(MediaStore.Images.Media.RELATIVE_PATH) + " "
                    + values.getAsString(MediaStore.Images.Media.MIME_TYPE) + " pending "
                    + values.getAsInteger(MediaStore.Images.Media.IS_PENDING) + " "
                    + values.getAsString(MediaStore.Images.Media.DISPLAY_NAME).replaceAll("[0-9]", "0"));
            return full ? null : PLACE;
        }
        @Override public int update(Uri uri, ContentValues values, String where, String[] arguments) {
            calls.add("update " + uri.getLastPathSegment() + " " + values);
            return 1;
        }
        @Override public int delete(Uri uri, String where, String[] arguments) {
            calls.add("delete " + uri.getLastPathSegment());
            return 1;
        }
        @Override public Cursor query(Uri uri, String[] columns, String where, String[] arguments, String order) {
            return null;
        }
        @Override public String getType(Uri uri) { return "image/png"; }
    }

    private final Gallery gallery = new Gallery();

    @Before public void prepare() {
        FakeNative.reset();
        FakeAchievements.reset();
        FakeHttp.reset();
        ShadowToast.reset();
        app = RuntimeEnvironment.getApplication();
        ShadowContentResolver.registerProviderInternal("media", gallery);
    }

    @After public void close() throws Exception {
        if (controller != null) controller.pause().stop().destroy();
        SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
    }

    @Test public void theMenusButtonPutsThePictureInTheGallery() throws Exception {
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        shadowOf(app.getContentResolver()).registerOutputStream(PLACE, written);
        PlayerActivity activity = open("Jeu libre (Europe).gba", new byte[0x200]);
        FakeNative.picture = new int[]{2, 1, RED, GREEN};
        activity.menuPart.togglePlayerMenu();
        pump(activity);
        button("Capture d'écran").performClick();
        pump(activity);
        assertEquals(Arrays.asList("insert Pictures/RavenEmu image/png pending 1 Jeu libre 0000-00-00 00.00.00.png",
                "update 7 is_pending=0"), gallery.calls);
        assertEquals("Capture enregistrée dans Images/RavenEmu", ShadowToast.getTextOfLatestToast());
        assertTrue("The menu stays open, as in the beta", activity.playerMenu.isShowing());
        Bitmap picture = BitmapFactory.decodeByteArray(written.toByteArray(), 0, written.size());
        assertEquals(8, picture.getWidth());
        assertEquals(4, picture.getHeight());
        assertEquals(RED, picture.getPixel(3, 3));
        assertEquals("No blur between two pixels", GREEN, picture.getPixel(4, 0));
    }

    @Test public void halfAPictureNeverStaysInTheGallery() throws Exception {
        // A full storage, known only once everything is written.
        shadowOf(app.getContentResolver()).registerOutputStream(PLACE, new OutputStream() {
            @Override public void write(int value) {}
            @Override public void close() throws IOException { throw new IOException("plein"); }
        });
        Bitmap picture = PlayerScreenshots.picture(new int[]{1, 1, RED}, false);
        assertThrows(IOException.class, () -> PictureGallery.save(app, picture, "Jeu.png"));
        assertEquals("delete 7", gallery.calls.get(gallery.calls.size() - 1));
        assertEquals(2, gallery.calls.size());
        gallery.full = true;
        IOException refused = assertThrows(IOException.class, () -> PictureGallery.save(app, picture, "Jeu.png"));
        assertEquals("galerie indisponible", refused.getMessage());
    }

    @Test public void beforeAndroid10ThePictureStaysInRavenEmusFolder() throws Exception {
        final int version = Build.VERSION.SDK_INT;
        ReflectionHelpers.setStaticField(Build.VERSION.class, "SDK_INT", Build.VERSION_CODES.P);
        try {
            Bitmap picture = PlayerScreenshots.picture(new int[]{1, 1, GREEN}, false);
            assertEquals("le dossier Images de RavenEmu", PictureGallery.save(app, picture, "Jeu.png"));
            File file = new File(app.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "RavenEmu/Jeu.png");
            assertEquals(GREEN, BitmapFactory.decodeFile(file.getPath()).getPixel(0, 0));
            assertTrue("The gallery would ask for a permission", gallery.calls.isEmpty());
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION.class, "SDK_INT", version);
        }
    }

    @Test public void withoutAPictureThePlayerIsTold() throws Exception {
        PlayerActivity activity = open("Libre.gb", new byte[0x180]);
        activity.screenshotPart.take();
        pump(activity);
        assertEquals("Capture impossible : aucune image à l'écran", ShadowToast.getTextOfLatestToast());
        assertTrue(gallery.calls.isEmpty());
    }

    @Test public void eachConsolesPictureIsEnlargedToItsShape() throws Exception {
        assertSize(640, 576, 160, 144, false);
        assertSize(960, 640, 240, 160, false);
        assertSize(1024, 1536, 256, 384, false);
        // The Nintendo 64's frames, whatever their size, on a 4:3 television.
        assertSize(1280, 960, 320, 240, true);
        assertSize(1280, 960, 640, 480, true);
        assertSize(1536, 1152, 640, 576, true);
        assertThrows(IOException.class, () -> PlayerScreenshots.picture(new int[]{2, 2, RED}, false));
        assertThrows(IOException.class, () -> PlayerScreenshots.picture(new int[]{-1, -1, RED}, false));
    }

    @Test public void theNameIsTheGamesWithoutWhatAFileSystemRefuses() {
        LocalDateTime at = LocalDateTime.of(2026, 10, 24, 22, 10, 5);
        assertEquals("Pokémon Émeraude 2026-10-24 22.10.05.png", PlayerScreenshots.fileName("Pokémon Émeraude", at));
        assertEquals("A  B   C 2026-10-24 22.10.05.png", PlayerScreenshots.fileName("A: B / C?", at));
        assertEquals("RavenEmu 2026-10-24 22.10.05.png", PlayerScreenshots.fileName("???", at));
        String base = new String(new char[79]).replace('\0', 'a');
        assertEquals(base + "b 2026-10-24 22.10.05.png", PlayerScreenshots.fileName(base + "bcd", at));
        assertEquals("A letter on two characters stays whole", base + "\ud83c\udfae 2026-10-24 22.10.05.png",
                PlayerScreenshots.fileName(base + "\ud83c\udfaed", at));
    }

    private static void assertSize(int width, int height, int frameWidth, int frameHeight, boolean television)
            throws IOException {
        int[] frame = new int[2 + frameWidth * frameHeight];
        Arrays.fill(frame, RED);
        frame[0] = frameWidth;
        frame[1] = frameHeight;
        Bitmap picture = PlayerScreenshots.picture(frame, television);
        assertEquals(width, picture.getWidth());
        assertEquals(height, picture.getHeight());
        assertEquals(RED, picture.getPixel(width / 2, height / 2));
        picture.recycle();
    }

    private static View button(String label) {
        View found = find(ShadowDialog.getLatestDialog().getWindow().getDecorView(), label);
        assertNotNull(label, found);
        return found;
    }

    private static View find(View view, String label) {
        if (view instanceof TextView && label.contentEquals(((TextView) view).getText())) return view;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
            View found = find(((ViewGroup) view).getChildAt(i), label);
            if (found != null) return found;
        }
        return null;
    }

    private PlayerActivity open(String title, byte[] rom) throws Exception {
        String key = RomLibrary.importRom(app.getFilesDir(), title, rom).key;
        controller = Robolectric.buildActivity(PlayerActivity.class,
                new Intent(app, PlayerActivity.class).putExtra(PlayerActivity.EXTRA_ROM_KEY, key))
                .create().start().resume().visible();
        PlayerActivity activity = controller.get();
        activity.onWindowFocusChanged(true);
        pump(activity);
        return activity;
    }

    private static void pump(PlayerActivity activity) throws Exception {
        QueuedGl gl = Shadow.extract(activity.surface);
        for (int i = 0; i < 5; i++) {
            SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
            gl.drain();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }
}
