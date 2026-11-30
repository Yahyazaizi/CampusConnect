package com.campusconnect.app.data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/** Analyse stricte : « 31/02/2026 » ou « 25:00 » sont refusés. Partagé par les formulaires d'événements et de covoiturage. */
public final class DateTimeInput {
    private DateTimeInput() {}

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);

    public static ParsedStart parse(String date, String time, ZoneId zone) {
        String dateError = null;
        String timeError = null;
        LocalDate day = null;
        try {
            day = LocalDate.parse(Texts.trim(date), DATE_FORMAT);
        } catch (DateTimeParseException e) {
            dateError = "Date invalide (format jj/mm/aaaa).";
        }
        LocalTime hour = null;
        try {
            hour = LocalTime.parse(Texts.trim(time), TIME_FORMAT);
        } catch (DateTimeParseException e) {
            timeError = "Heure invalide (format hh:mm).";
        }
        Long millis = null;
        if (day != null && hour != null) {
            millis = LocalDateTime.of(day, hour).atZone(zone).toInstant().toEpochMilli();
        }
        return new ParsedStart(millis, dateError, timeError);
    }
}
