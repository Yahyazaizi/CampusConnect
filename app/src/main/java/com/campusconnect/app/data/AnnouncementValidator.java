package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

// --- Saisie administrateur ---
public final class AnnouncementValidator {
    private AnnouncementValidator() {}

    public static final int MAX_TITLE = 120;
    public static final int MAX_BODY = 5000;

    @Nullable
    private static LocalDate parseDate(String raw) {
        try {
            return LocalDate.parse(Texts.trim(raw));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static Map<String, String> validate(AnnouncementForm f, LocalDate today) {
        Map<String, String> errors = new LinkedHashMap<>();
        String title = Texts.trim(f.getTitle());
        String body = Texts.trim(f.getBody());
        if (title.isEmpty()) errors.put(AF.TITLE, "Le titre est obligatoire.");
        else if (title.length() > MAX_TITLE) errors.put(AF.TITLE, MAX_TITLE + " caractères maximum.");
        if (body.isEmpty()) errors.put(AF.BODY, "Le contenu est obligatoire.");
        else if (body.length() > MAX_BODY) errors.put(AF.BODY, MAX_BODY + " caractères maximum.");
        boolean catOk = false;
        for (AnnouncementCategory c : AnnouncementCategory.values()) if (c.name().equals(f.getCategory())) catOk = true;
        if (!catOk) errors.put(AF.CATEGORY, "Catégorie invalide.");
        boolean prioOk = false;
        for (AnnouncementPriority p : AnnouncementPriority.values()) if (p.name().equals(f.getPriority())) prioOk = true;
        if (!prioOk) errors.put(AF.PRIORITY, "Priorité invalide.");
        if (Texts.isNotBlank(f.getExpires())) {
            LocalDate date = parseDate(f.getExpires());
            if (date == null) errors.put(AF.EXPIRES, "Date invalide (format 2026-12-31) ou laisse vide.");
            else if (date.isBefore(today)) errors.put(AF.EXPIRES, "La date d'expiration est déjà passée.");
        }
        return errors;
    }

    /** L'annonce expire à la fin du jour indiqué (minuit suivant, fuseau zone). Null si pas d'expiration. */
    @Nullable
    public static Long expiresAtMillis(String expires, ZoneId zone) {
        if (Texts.isBlank(expires)) return null;
        LocalDate date = parseDate(expires);
        if (date == null) return null;
        return date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
    }
}
