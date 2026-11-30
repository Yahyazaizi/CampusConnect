package com.campusconnect.app.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import com.campusconnect.app.R;

/** Petits utilitaires de rendu partagés par les écrans d'offres (Surface arrondie + couleur translucide de la version Compose). */
final class JobUi {
    static final int APPLIED_TEXT = 0xFF16A34A;       // Color(0xFF16A34A)
    static final int APPLIED_BG = 0xFF22C55E;         // Color(0xFF22C55E).copy(alpha = 0.15f)

    private JobUi() {}

    static int green(Context c) { return ContextCompat.getColor(c, R.color.emsi_primary_green); }
    static int gold(Context c) { return ContextCompat.getColor(c, R.color.emsi_gold); }

    static float dp(View v, float dp) { return dp * v.getResources().getDisplayMetrics().density; }

    /** Surface(shape = RoundedCornerShape(radiusDp), color = color.copy(alpha)) */
    static void roundedBackground(View v, int color, float alpha, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(ColorUtils.setAlphaComponent(color, Math.round(alpha * 255)));
        d.setCornerRadius(dp(v, radiusDp));
        v.setBackground(d);
    }

    static void circleBackground(View v, int color, float alpha) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(ColorUtils.setAlphaComponent(color, Math.round(alpha * 255)));
        v.setBackground(d);
    }
}
