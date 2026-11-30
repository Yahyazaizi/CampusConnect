package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Heures « HH:mm » (accepte aussi « 8:30 », « 08h30 », « 8h »), converties en minutes depuis minuit. */
public final class Hhmm {
    private Hhmm() {}

    private static final Pattern RE = Pattern.compile("^(\\d{1,2})\\s*[:hH]\\s*(\\d{2})?$");

    @Nullable
    public static Integer parse(@Nullable String raw) {
        Matcher m = RE.matcher(raw == null ? "" : Texts.trim(raw));
        if (!m.matches()) return null;
        int h = Integer.parseInt(m.group(1));
        int min = m.group(2) == null || m.group(2).isEmpty() ? 0 : Integer.parseInt(m.group(2));
        return (h >= 0 && h <= 23 && min >= 0 && min <= 59) ? h * 60 + min : null;
    }

    public static String format(int minutes) {
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }
}
