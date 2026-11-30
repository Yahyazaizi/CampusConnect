package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class AnnouncementValidatorTest {
    private final LocalDate today = LocalDate.of(2026, 10, 27);

    private static Set<String> set(String... s) {
        return new HashSet<>(Arrays.asList(s));
    }

    private static String rep(String s, int n) {
        return String.join("", Collections.nCopies(n, s));
    }

    private static AnnouncementForm good() {
        return form("Fermeture exceptionnelle", "Le campus sera fermé lundi.", "GENERAL", "NORMALE", "");
    }

    private static AnnouncementForm form(String title, String body, String category, String priority, String expires) {
        return new AnnouncementForm("", title, body, category, priority, expires);
    }

    private static AnnouncementForm good(String title, String body) {
        return form(title, body, "GENERAL", "NORMALE", "");
    }

    private static AnnouncementForm goodExpires(String expires) {
        return form("Fermeture exceptionnelle", "Le campus sera fermé lundi.", "GENERAL", "NORMALE", expires);
    }

    private Map<String, String> v(AnnouncementForm f) {
        return AnnouncementValidator.validate(f, today);
    }

    @Test
    public void annonceValide() {
        assertTrue(v(good()).isEmpty());
        assertTrue(v(form("Fermeture exceptionnelle", "Le campus sera fermé lundi.", "EXAMENS", "URGENTE", "2026-12-31")).isEmpty());
    }

    @Test
    public void titreEtContenuObligatoires() {
        Map<String, String> e = v(new AnnouncementForm());
        assertEquals(set(AF.TITLE, AF.BODY), e.keySet());
        assertEquals(set(AF.TITLE, AF.BODY), v(good("  ", "\n")).keySet());
    }

    @Test
    public void longueursMaximales() {
        assertTrue(v(good(rep("t", 120), rep("b", 5000))).isEmpty());
        Map<String, String> e = v(good(rep("t", 121), rep("b", 5001)));
        assertEquals(set(AF.TITLE, AF.BODY), e.keySet());
    }

    @Test
    public void categorieEtPrioriteInconnuesRefusees() {
        Map<String, String> e = v(form("Fermeture exceptionnelle", "Le campus sera fermé lundi.", "PIRATE", "MEGA", ""));
        assertEquals(set(AF.CATEGORY, AF.PRIORITY), e.keySet());
    }

    @Test
    public void dateDExpiration() {
        assertTrue(v(goodExpires("")).isEmpty());
        assertTrue(v(goodExpires("2026-10-27")).isEmpty());   // aujourd'hui : accepté
        assertEquals(set(AF.EXPIRES), v(goodExpires("2026-10-26")).keySet());
        assertEquals(set(AF.EXPIRES), v(goodExpires("31/12/2026")).keySet());
        assertEquals(set(AF.EXPIRES), v(goodExpires("2026-02-30")).keySet());
    }

    @Test
    public void lAnnonceExpireALaFinDuJourIndique() {
        ZoneId utc = ZoneId.of("UTC");
        // 2026-10-27 -> expire le 2026-10-28 à 00:00 UTC
        long expected = LocalDate.of(2026, 10, 28).atStartOfDay(utc).toInstant().toEpochMilli();
        assertEquals(Long.valueOf(expected), AnnouncementValidator.expiresAtMillis("2026-10-27", utc));
        assertNull(AnnouncementValidator.expiresAtMillis("", utc));
        assertNull(AnnouncementValidator.expiresAtMillis("pas une date", utc));
    }
}
