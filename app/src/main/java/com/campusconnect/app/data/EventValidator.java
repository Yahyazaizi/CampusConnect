package com.campusconnect.app.data;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

// --- Formulaire de création (administrateur) ---
public final class EventValidator {
    private EventValidator() {}

    public static final int MAX_TITLE = 120;
    public static final int MAX_LOCATION = 120;
    public static final int MAX_DESCRIPTION = 2000;
    public static final int MIN_DURATION = 15;
    public static final int MAX_DURATION = 24 * 60;

    public static EventFormResult validate(String title, String description, String location, String capacity,
                                           String date, String time, String durationMinutes, long nowMillis) {
        return validate(title, description, location, capacity, date, time, durationMinutes, nowMillis, ZoneId.systemDefault());
    }

    public static EventFormResult validate(String title, String description, String location, String capacity,
                                           String date, String time, String durationMinutes, long nowMillis, ZoneId zone) {
        Map<String, String> errors = new LinkedHashMap<>();

        String t = Texts.trim(title);
        if (t.isEmpty()) errors.put(EventFields.TITLE, "Le titre est obligatoire.");
        else if (t.length() > MAX_TITLE) errors.put(EventFields.TITLE, MAX_TITLE + " caractères maximum.");

        String loc = Texts.trim(location);
        if (loc.isEmpty()) errors.put(EventFields.LOCATION, "Le lieu est obligatoire.");
        else if (loc.length() > MAX_LOCATION) errors.put(EventFields.LOCATION, MAX_LOCATION + " caractères maximum.");

        String desc = Texts.trim(description);
        if (desc.length() > MAX_DESCRIPTION) errors.put(EventFields.DESCRIPTION, MAX_DESCRIPTION + " caractères maximum.");

        Integer cap = Texts.toIntOrNull(Texts.trim(capacity));
        if (cap == null || cap < 1 || cap > EventEngine.MAX_CAPACITY) {
            errors.put(EventFields.CAPACITY, "Entre 1 et " + EventEngine.MAX_CAPACITY + " places.");
        }

        Integer dur = Texts.toIntOrNull(Texts.trim(durationMinutes));
        if (dur == null || dur < MIN_DURATION || dur > MAX_DURATION) {
            errors.put(EventFields.DURATION, "Entre " + MIN_DURATION + " et " + MAX_DURATION + " minutes.");
        }

        ParsedStart parsed = DateTimeInput.parse(date, time, zone);
        if (parsed.getDateError() != null) errors.put(EventFields.DATE, parsed.getDateError());
        if (parsed.getTimeError() != null) errors.put(EventFields.TIME, parsed.getTimeError());
        long start = parsed.getMillis() != null ? parsed.getMillis() : 0L;
        if (parsed.getMillis() != null && start <= nowMillis) errors.put(EventFields.DATE, "L'événement doit commencer dans le futur.");

        if (!errors.isEmpty() || cap == null || dur == null) return new EventFormResult(errors, null);
        return new EventFormResult(errors, new EventDraft(t, desc, loc, cap, start, start + dur * 60_000L));
    }
}
