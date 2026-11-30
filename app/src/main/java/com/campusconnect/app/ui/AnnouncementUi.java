package com.campusconnect.app.ui;

import android.graphics.Typeface;
import android.widget.TextView;
import com.campusconnect.app.data.Announcement;
import java.text.SimpleDateFormat;
import java.util.Locale;

/** Utilitaires partagés par les écrans d'annonces (formatDate, poids de titre). */
final class AnnouncementUi {
    private AnnouncementUi() {}

    /** private fun formatDate(a: Announcement) du Compose. */
    static String formatDate(Announcement a) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(a.getCreatedAt().toDate());
    }

    static SimpleDateFormat detailFormat() { return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE); }

    /** fontWeight = if (unread) Bold else Normal. */
    static void setBold(TextView tv, boolean bold) {
        tv.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.create("sans-serif", Typeface.NORMAL));
    }
}
