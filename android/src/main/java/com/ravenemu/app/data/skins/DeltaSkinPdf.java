package com.ravenemu.app.data.skins;

import com.ravenemu.app.data.skins.DeltaSkin.Kind;
import com.ravenemu.app.data.skins.DeltaSkinException.Code;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import android.util.LruCache;
import java.io.File;
import java.io.IOException;

/** A skin's PDF through the platform's PdfRenderer, as the beta's
 * DeltaSkinPdfRenderer: its page count and size when importing, and its page
 * drawn at the panel's size for the player, kept in a bounded cache. Disk and
 * rendering: off the UI thread. */
public final class DeltaSkinPdf {
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(cacheBytes()) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getAllocationByteCount(); }
    };

    private DeltaSkinPdf() {}

    public static DeltaSkinArchive.PdfInfo inspect(File pdf) throws IOException {
        try (ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer renderer = new PdfRenderer(descriptor)) {
            if (renderer.getPageCount() <= 0) throw new IOException("PDF sans page");
            try (PdfRenderer.Page page = renderer.openPage(0)) {
                return new DeltaSkinArchive.PdfInfo(renderer.getPageCount(), page.getWidth(), page.getHeight());
            }
        } catch (SecurityException | IllegalStateException unreadable) {
            throw new IOException("PDF illisible", unreadable);
        }
    }

    /** The page at this size, transparent where the skin is. */
    public static Bitmap render(File pdf, String sha256, Kind kind, int width, int height) throws DeltaSkinException {
        if (width <= 0 || height <= 0) throw new DeltaSkinException(Code.INVALID_MAPPING_SIZE, "Taille du skin nulle");
        // The file's fixed name tells the kind and the orientation apart.
        String key = sha256 + "|" + kind.name() + "|" + pdf.getName() + "|" + width + "|" + height;
        synchronized (CACHE) {
            Bitmap cached = CACHE.get(key);
            if (cached != null && !cached.isRecycled()) return cached;
        }
        Bitmap bitmap;
        try (ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer renderer = new PdfRenderer(descriptor)) {
            if (renderer.getPageCount() != 1)
                throw new DeltaSkinException(Code.PDF_MULTIPLE_PAGES, "Le PDF doit contenir exactement une page");
            try (PdfRenderer.Page page = renderer.openPage(0)) {
                bitmap = renderOn(Color.BLACK, page, width, height);
                Bitmap onWhite = renderOn(Color.WHITE, page, width, height);
                recoverTransparency(onWhite, bitmap);
                onWhite.recycle();
            }
        } catch (DeltaSkinException error) {
            throw error;
        } catch (IOException | RuntimeException error) {
            throw new DeltaSkinException(Code.PDF_INVALID, "Le PDF du skin est illisible", error);
        }
        synchronized (CACHE) {
            CACHE.put(key, bitmap);
        }
        return bitmap;
    }

    private static Bitmap renderOn(int background, PdfRenderer.Page page, int width, int height) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(background);
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
        return bitmap;
    }

    /** Gives the page rendered on black its transparency back, a few rows at a time. */
    private static void recoverTransparency(Bitmap onWhite, Bitmap onBlack) {
        int width = onBlack.getWidth(), height = onBlack.getHeight();
        int rows = Math.min(height, 32);
        int[] white = new int[width * rows], black = new int[width * rows];
        for (int top = 0; top < height; top += rows) {
            int count = Math.min(rows, height - top);
            onWhite.getPixels(white, 0, width, 0, top, width, count);
            onBlack.getPixels(black, 0, width, 0, top, width, count);
            DeltaSkinTransparency.recover(white, black, width * count);
            onBlack.setPixels(black, 0, width, 0, top, width, count);
        }
    }

    /** A replaced or removed skin's pages. */
    public static void invalidate(String sha256) {
        if (sha256 == null) return;
        synchronized (CACHE) {
            for (String key : CACHE.snapshot().keySet()) if (key.startsWith(sha256 + "|")) CACHE.remove(key);
        }
    }

    private static int cacheBytes() {
        long suggested = Runtime.getRuntime().maxMemory() / 16;
        return (int) Math.max(8L * 1024 * 1024, Math.min(32L * 1024 * 1024, suggested));
    }
}
