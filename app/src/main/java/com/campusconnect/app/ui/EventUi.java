package com.campusconnect.app.ui;

import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.widget.TextView;
import androidx.core.graphics.ColorUtils;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.journeyapps.barcodescanner.BarcodeEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Éléments d'interface partagés par les écrans du module événements (ancien EventUi.kt). */
final class EventUi {
    static final int SUCCESS_GREEN = 0xFF2E7D32;
    static final int WARNING_ORANGE = 0xFFE65100;
    private static final float EXTRA_LARGE_RADIUS_DP = 28f;   // MaterialTheme.shapes.extraLarge

    private EventUi() {}

    static String formatEventDate(long ms) {
        return new SimpleDateFormat("EEE dd MMM yyyy · HH:mm", Locale.FRANCE).format(new Date(ms));
    }

    static String formatHour(long ms) {
        return new SimpleDateFormat("HH:mm", Locale.FRANCE).format(new Date(ms));
    }

    static Bitmap qrBitmap(String text) {
        try {
            return new BarcodeEncoder().encodeBitmap(text, BarcodeFormat.QR_CODE, 700, 700);
        } catch (WriterException e) {
            throw new IllegalStateException(e);   // Kotlin n'a pas d'exceptions contrôlées : même effet qu'avant
        }
    }

    /**
     * Équivalent de StatusChip : texte coloré sur fond de la même couleur à 15 % d'opacité, coins extraLarge.
     * Le TextView doit déjà porter la police LabelMedium et le padding 10 dp × 4 dp (voir item_*.xml).
     */
    static void bindStatusChip(TextView chip, String text, int color) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ColorUtils.setAlphaComponent(color, 38));   // 0,15 × 255 = 38
        bg.setCornerRadius(EXTRA_LARGE_RADIUS_DP * chip.getResources().getDisplayMetrics().density);
        chip.setBackground(bg);
        chip.setTextColor(color);
        chip.setText(text);
    }
}
