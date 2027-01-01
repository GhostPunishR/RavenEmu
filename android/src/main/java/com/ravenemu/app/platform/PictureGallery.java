package com.ravenemu.app.platform;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** PNG pictures in the phone's gallery, in Images/RavenEmu, as the beta's.
 * Since Android 10 no permission is needed. On Android 8 and 9 the gallery
 * asks for one: the picture goes to RavenEmu's own pictures folder instead. */
public final class PictureGallery {
    private static final String FOLDER = "RavenEmu";

    private PictureGallery() {}

    /** Writes the picture, or nothing: never half of one. Returns where it is,
     * to tell the player. Not on the UI thread. */
    public static String save(Context context, Bitmap picture, String name) throws IOException {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return saveToFolder(context, picture, name);
        ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + FOLDER);
        // Hidden from the gallery until it is whole.
        values.put(MediaStore.Images.Media.IS_PENDING, 1);
        Uri place = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (place == null) throw new IOException("galerie indisponible");
        boolean kept = false;
        try {
            try (OutputStream output = resolver.openOutputStream(place)) {
                write(picture, output);
            }
            values.clear();
            values.put(MediaStore.Images.Media.IS_PENDING, 0);
            kept = resolver.update(place, values, null, null) > 0;
            if (!kept) throw new IOException("galerie indisponible");
        } finally {
            if (!kept) resolver.delete(place, null, null);
        }
        return "Images/" + FOLDER;
    }

    private static String saveToFolder(Context context, Bitmap picture, String name) throws IOException {
        File pictures = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (pictures == null) throw new IOException("stockage indisponible");
        File folder = new File(pictures, FOLDER), file = new File(folder, name);
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("stockage indisponible");
        boolean kept = false;
        try (OutputStream output = new FileOutputStream(file)) {
            write(picture, output);
            kept = true;
        } finally {
            if (!kept) file.delete();
        }
        return "le dossier Images de RavenEmu";
    }

    private static void write(Bitmap picture, OutputStream output) throws IOException {
        if (output == null || !picture.compress(Bitmap.CompressFormat.PNG, 100, output))
            throw new IOException("écriture refusée");
    }
}
