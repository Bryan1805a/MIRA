package com.mira.app.util;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** An in-memory, resized photo. Re-encoding also drops the source file's metadata. */
public final class PhotoAttachment {
    private static final int MAX_SIDE = 1600;
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    private final Bitmap preview;
    private final byte[] jpeg;

    private PhotoAttachment(Bitmap preview, byte[] jpeg) {
        this.preview = preview;
        this.jpeg = jpeg;
    }

    public Bitmap preview() {
        return preview;
    }

    public byte[] jpeg() {
        return jpeg;
    }

    public static PhotoAttachment read(ContentResolver resolver, Uri uri) throws IOException {
        Bitmap bitmap = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                ? readModern(resolver, uri)
                : readLegacy(resolver, uri);
        if (bitmap == null) {
            throw new IOException("The selected image could not be decoded.");
        }

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, bytes) || bytes.size() > MAX_BYTES) {
            throw new IOException("The selected photo is too large.");
        }
        return new PhotoAttachment(bitmap, bytes.toByteArray());
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    private static Bitmap readModern(ContentResolver resolver, Uri uri) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri),
                (decoder, info, source) -> {
                    int width = info.getSize().getWidth();
                    int height = info.getSize().getHeight();
                    double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(width, height));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    decoder.setTargetSize(Math.max(1, (int) (width * scale)),
                            Math.max(1, (int) (height * scale)));
                });
    }

    private static Bitmap readLegacy(ContentResolver resolver, Uri uri) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(stream, null, options);
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        int largestSide = Math.max(options.outWidth, options.outHeight);
        while (largestSide / options.inSampleSize > MAX_SIDE) {
            options.inSampleSize *= 2;
        }
        try (InputStream stream = resolver.openInputStream(uri)) {
            return BitmapFactory.decodeStream(stream, null, options);
        }
    }
}
