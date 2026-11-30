package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Set;

public enum Weekday {
    MON("Lundi", "Lun", DayOfWeek.MONDAY, "lundi", "lun", "monday", "mon", "1"),
    TUE("Mardi", "Mar", DayOfWeek.TUESDAY, "mardi", "mar", "tuesday", "tue", "2"),
    WED("Mercredi", "Mer", DayOfWeek.WEDNESDAY, "mercredi", "mer", "wednesday", "wed", "3"),
    THU("Jeudi", "Jeu", DayOfWeek.THURSDAY, "jeudi", "jeu", "thursday", "thu", "4"),
    FRI("Vendredi", "Ven", DayOfWeek.FRIDAY, "vendredi", "ven", "friday", "fri", "5"),
    SAT("Samedi", "Sam", DayOfWeek.SATURDAY, "samedi", "sam", "saturday", "sat", "6"),
    SUN("Dimanche", "Dim", DayOfWeek.SUNDAY, "dimanche", "dim", "sunday", "sun", "7");

    private final String label;
    private final String shortName;
    private final DayOfWeek javaDay;
    private final Set<String> aliases;

    Weekday(String label, String shortName, DayOfWeek javaDay, String... aliases) {
        this.label = label;
        this.shortName = shortName;
        this.javaDay = javaDay;
        this.aliases = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(aliases)));
    }

    public String getLabel() { return label; }

    /** Abréviation (« Lun »…). */
    public String getShort() { return shortName; }

    public DayOfWeek getJavaDay() { return javaDay; }

    /** Accepte « Lundi », « lun. », « Monday », « 1 »… Renvoie null si non reconnu. */
    @Nullable
    public static Weekday parse(@Nullable String raw) {
        if (raw == null) return null;
        String key = Texts.trimEnd(Texts.trim(raw).toLowerCase(Locale.ROOT), '.');
        for (Weekday d : values()) if (d.aliases.contains(key)) return d;
        return null;
    }

    public static Weekday of(DayOfWeek day) {
        for (Weekday d : values()) if (d.javaDay == day) return d;
        throw new NoSuchElementException();
    }

    public static Weekday of(LocalDate date) {
        return of(date.getDayOfWeek());
    }
}
