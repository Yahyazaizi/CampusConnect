package com.campusconnect.app.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import androidx.annotation.Nullable;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public final class ImageUtils {
    private ImageUtils() {}

    @Nullable
    public static byte[] compressToJpeg(Context context, Uri uri) {
        return compressToJpeg(context, uri, 512, 85);
    }

    /** Décode l'image choisie, la réduit (côté max 512 px) et la compresse en JPEG. Null si illisible. */
    @Nullable
    public static byte[] compressToJpeg(Context context, Uri uri, final int maxSide, int quality) {
        try {
            Bitmap bitmap;
            if (Build.VERSION.SDK_INT >= 28) {
                // ImageDecoder applique aussi l'orientation EXIF
                bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.getContentResolver(), uri),
                        (decoder, info, source) -> {
                            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                            float scale = (float) maxSide / Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                            if (scale < 1f) {
                                decoder.setTargetSize(
                                        Math.max((int) (info.getSize().getWidth() * scale), 1),
                                        Math.max((int) (info.getSize().getHeight() * scale), 1));
                            }
                        });
            } else {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                    if (in != null) BitmapFactory.decodeStream(in, null, bounds);
                }
                int sample = 1;
                while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2;
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sample;
                Bitmap decoded = null;
                try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                    if (in != null) decoded = BitmapFactory.decodeStream(in, null, opts);
                }
                if (decoded == null) throw new IllegalStateException("image illisible");
                bitmap = decoded;
            }
            try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out);
                return out.toByteArray();
            }
        } catch (Exception | OutOfMemoryError e) {
            return null;   // équivalent de runCatching { ... }.getOrNull()
        }
    }
}
