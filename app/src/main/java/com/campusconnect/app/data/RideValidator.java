package com.campusconnect.app.data;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

public final class RideValidator {
    private RideValidator() {}

    private static final Pattern CITY = Pattern.compile("^\\p{L}[\\p{L} '’.-]*$");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    public static final int CITY_MIN = 2;
    public static final int CITY_MAX = 60;
    public static final int MAX_DESCRIPTION = 500;
    public static final int MAX_MEETING = 120;
    public static final int MAX_CONTACT = 60;

    private static Tuple2<String, String> city(String value, String label) {
        String v = SPACES.matcher(Texts.trim(value)).replaceAll(" ");
        String error;
        if (v.isEmpty()) error = label + " obligatoire.";
        else if (v.length() < CITY_MIN || v.length() > CITY_MAX || !CITY.matcher(v).matches()) {
            error = label + " invalide (lettres, espaces, apostrophes et tirets).";
        } else error = null;
        return new Tuple2<>(v, error);
    }

    public static RideFormResult validate(String fromCity, String toCity, String date, String time,
                                          String seats, String contribution, String description, String meetingPoint,
                                          String contact, long nowMillis) {
        return validate(fromCity, toCity, date, time, seats, contribution, description, meetingPoint, contact,
                nowMillis, ZoneId.systemDefault());
    }

    public static RideFormResult validate(String fromCity, String toCity, String date, String time,
                                          String seats, String contribution, String description, String meetingPoint,
                                          String contact, long nowMillis, ZoneId zone) {
        Map<String, String> errors = new LinkedHashMap<>();

        Tuple2<String, String> f = city(fromCity, "La ville de départ");
        String from = f.getFirst();
        String fromError = f.getSecond();
        if (fromError != null) errors.put(RideFields.FROM, fromError);
        Tuple2<String, String> t = city(toCity, "La destination");
        String to = t.getFirst();
        String toError = t.getSecond();
        if (toError != null) errors.put(RideFields.TO, toError);
        if (fromError == null && toError == null
                && Texts.trim(AnnouncementEngine.normalize(from)).equals(Texts.trim(AnnouncementEngine.normalize(to)))) {
            errors.put(RideFields.TO, "Le départ et la destination doivent être différents.");
        }

        ParsedStart parsed = DateTimeInput.parse(date, time, zone);
        if (parsed.getDateError() != null) errors.put(RideFields.DATE, parsed.getDateError());
        if (parsed.getTimeError() != null) errors.put(RideFields.TIME, parsed.getTimeError());
        long departure = parsed.getMillis() != null ? parsed.getMillis() : 0L;
        if (parsed.getMillis() != null) {
            if (departure <= nowMillis) errors.put(RideFields.DATE, "Le départ doit être dans le futur.");
            else if (departure > nowMillis + RideEngine.MAX_HORIZON_MS) errors.put(RideFields.DATE, "Le départ ne peut pas dépasser 6 mois.");
        }

        Integer nSeats = Texts.toIntOrNull(Texts.trim(seats));
        if (nSeats == null || nSeats < 1 || nSeats > RideEngine.MAX_SEATS) {
            errors.put(RideFields.SEATS, "Entre 1 et " + RideEngine.MAX_SEATS + " places.");
        }

        // Contribution facultative : vide = 0 (gratuit)
        String c = Texts.trim(contribution);
        Integer nContribution = c.isEmpty() ? Integer.valueOf(0) : Texts.toIntOrNull(c);
        if (nContribution == null || nContribution < 0 || nContribution > RideEngine.MAX_CONTRIBUTION) {
            errors.put(RideFields.CONTRIBUTION, "Entre 0 et " + RideEngine.MAX_CONTRIBUTION + " " + RideLabels.RIDE_CURRENCY + " (laisse vide si gratuit).");
        }

        String desc = Texts.trim(description);
        if (desc.length() > MAX_DESCRIPTION) errors.put(RideFields.DESCRIPTION, MAX_DESCRIPTION + " caractères maximum.");
        String meeting = Texts.trim(meetingPoint);
        if (meeting.length() > MAX_MEETING) errors.put(RideFields.MEETING, MAX_MEETING + " caractères maximum.");
        String contactText = Texts.trim(contact);
        if (contactText.length() > MAX_CONTACT) errors.put(RideFields.CONTACT, MAX_CONTACT + " caractères maximum.");

        if (!errors.isEmpty() || nSeats == null || nContribution == null) return new RideFormResult(errors, null);
        return new RideFormResult(errors, new RideDraft(from, to, departure, nSeats, nContribution, desc, meeting, contactText));
    }
}
