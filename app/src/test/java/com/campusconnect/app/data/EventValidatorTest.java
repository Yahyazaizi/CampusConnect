package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class EventValidatorTest {
    private final ZoneId zone = ZoneId.of("Africa/Casablanca");
    private final long now = LocalDateTime.of(2026, 11, 1, 12, 0).atZone(zone).toInstant().toEpochMilli();

    private static String rep(String s, int n) {
        return String.join("", Collections.nCopies(n, s));
    }

    /** Valeurs par défaut valides ; les paires clé/valeur passées en argument les remplacent. */
    private EventFormResult validate(String... overrides) {
        Map<String, String> v = new HashMap<>();
        v.put("title", "Hackathon");
        v.put("description", "48 h de code");
        v.put("location", "Amphi A");
        v.put("capacity", "30");
        v.put("date", "15/11/2026");
        v.put("time", "09:30");
        v.put("duration", "120");
        for (int i = 0; i < overrides.length; i += 2) v.put(overrides[i], overrides[i + 1]);
        return EventValidator.validate(v.get("title"), v.get("description"), v.get("location"), v.get("capacity"),
                v.get("date"), v.get("time"), v.get("duration"), now, zone);
    }

    @Test
    public void formulaireValideBrouillonCalculeDebutEtFin() {
        EventFormResult r = validate();
        assertTrue(r.getErrors().isEmpty());
        EventDraft d = r.getDraft();
        assertEquals("Hackathon", d.getTitle());
        assertEquals(30, d.getCapacity());
        assertEquals(LocalDateTime.of(2026, 11, 15, 9, 30).atZone(zone).toInstant().toEpochMilli(), d.getStartMillis());
        assertEquals(d.getStartMillis() + 120 * 60_000L, d.getEndMillis());
    }

    @Test
    public void lesTextesSontNettoyes() {
        EventDraft d = validate("title", "  Hackathon  ", "location", " Amphi A ", "description", "  ").getDraft();
        assertEquals("Hackathon", d.getTitle());
        assertEquals("Amphi A", d.getLocation());
        assertEquals("", d.getDescription());
    }

    @Test
    public void titreEtLieuObligatoiresLongueursMaximales() {
        assertNotNull(validate("title", "  ").getErrors().get(EventFields.TITLE));
        assertNotNull(validate("title", rep("t", 121)).getErrors().get(EventFields.TITLE));
        assertNull(validate("title", rep("t", 120)).getErrors().get(EventFields.TITLE));
        assertNotNull(validate("location", "").getErrors().get(EventFields.LOCATION));
        assertNotNull(validate("description", rep("d", 2001)).getErrors().get(EventFields.DESCRIPTION));
    }

    @Test
    public void capaciteEntre1Et10000() {
        for (String bad : Arrays.asList("", "0", "-3", "10001", "abc", "1.5")) {
            assertNotNull("capacité « " + bad + " » doit être refusée", validate("capacity", bad).getErrors().get(EventFields.CAPACITY));
        }
        assertNull(validate("capacity", "1").getErrors().get(EventFields.CAPACITY));
        assertNull(validate("capacity", "10000").getErrors().get(EventFields.CAPACITY));
    }

    @Test
    public void dureeEntre15MinutesEt24Heures() {
        for (String bad : Arrays.asList("", "14", "1441", "x")) {
            assertNotNull("durée « " + bad + " » doit être refusée", validate("duration", bad).getErrors().get(EventFields.DURATION));
        }
        assertNull(validate("duration", "15").getErrors().get(EventFields.DURATION));
        assertNull(validate("duration", "1440").getErrors().get(EventFields.DURATION));
    }

    @Test
    public void dateInvalideOuInexistanteRefusee() {
        for (String bad : Arrays.asList("", "2026-11-15", "15/13/2026", "31/02/2026", "32/01/2026", "15-11-2026", "hier")) {
            assertNotNull("date « " + bad + " » doit être refusée", validate("date", bad).getErrors().get(EventFields.DATE));
        }
    }

    @Test
    public void heureInvalideRefusee() {
        for (String bad : Arrays.asList("", "25:00", "09:60", "9h30", "9:30pm")) {
            assertNotNull("heure « " + bad + " » doit être refusée", validate("time", bad).getErrors().get(EventFields.TIME));
        }
        assertNull(validate("time", "23:59").getErrors().get(EventFields.TIME));
    }

    @Test
    public void debutDansLePasseRefuseYComprisLInstantPresent() {
        assertNotNull(validate("date", "01/11/2026", "time", "11:00").getErrors().get(EventFields.DATE));
        assertNotNull(validate("date", "01/11/2026", "time", "12:00").getErrors().get(EventFields.DATE));
        assertNull(validate("date", "01/11/2026", "time", "12:01").getErrors().get(EventFields.DATE));
    }

    @Test
    public void enCasDErreurAucunBrouillonNEstProduit() {
        assertNull(validate("capacity", "0").getDraft());
        assertNull(validate("date", "n'importe quoi").getDraft());
    }
}
