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

public class RideValidatorTest {
    private final ZoneId zone = ZoneId.of("Africa/Casablanca");
    private final long now = LocalDateTime.of(2026, 11, 1, 12, 0).atZone(zone).toInstant().toEpochMilli();

    private static String rep(String s, int n) {
        return String.join("", Collections.nCopies(n, s));
    }

    /** Valeurs par défaut valides ; les paires clé/valeur passées en argument les remplacent. */
    private RideFormResult validate(String... overrides) {
        Map<String, String> v = new HashMap<>();
        v.put("from", "Marrakech");
        v.put("to", "Casablanca");
        v.put("date", "15/11/2026");
        v.put("time", "08:30");
        v.put("seats", "3");
        v.put("contribution", "50");
        v.put("description", "Départ devant la fac");
        v.put("meeting", "Parking B");
        v.put("contact", "06 00 00 00 00");
        for (int i = 0; i < overrides.length; i += 2) v.put(overrides[i], overrides[i + 1]);
        return RideValidator.validate(v.get("from"), v.get("to"), v.get("date"), v.get("time"), v.get("seats"),
                v.get("contribution"), v.get("description"), v.get("meeting"), v.get("contact"), now, zone);
    }

    @Test
    public void formulaireValideBrouillonComplet() {
        RideFormResult r = validate();
        assertTrue(r.getErrors().isEmpty());
        RideDraft d = r.getDraft();
        assertEquals("Marrakech", d.getFromCity());
        assertEquals("Casablanca", d.getToCity());
        assertEquals(3, d.getSeats());
        assertEquals(50, d.getContribution());
        assertEquals(LocalDateTime.of(2026, 11, 15, 8, 30).atZone(zone).toInstant().toEpochMilli(), d.getDepartureMillis());
        assertEquals("Parking B", d.getMeetingPoint());
    }

    @Test
    public void contributionFacultativeVideEgalGratuit() {
        RideDraft d = validate("contribution", "  ", "description", "", "meeting", "", "contact", "").getDraft();
        assertEquals(0, d.getContribution());
        assertEquals("", d.getDescription());
        assertEquals("", d.getContact());
    }

    @Test
    public void villesEspacesNettoyesAccentsEtTiretsAcceptes() {
        RideDraft d = validate("from", "  Béni   Mellal ", "to", "Aït-Ourir").getDraft();
        assertEquals("Béni Mellal", d.getFromCity());
        assertEquals("Aït-Ourir", d.getToCity());
    }

    @Test
    public void villesVidesTropCourtesTropLonguesOuAvecCaracteresInterditsRefusees() {
        for (String bad : Arrays.asList("", "  ", "A", rep("x", 61), "Casa123", "<b>", "Ville;DROP", "42")) {
            assertNotNull("« " + bad + " » doit être refusée", validate("from", bad).getErrors().get(RideFields.FROM));
            assertNotNull("« " + bad + " » doit être refusée", validate("to", bad).getErrors().get(RideFields.TO));
        }
    }

    @Test
    public void departEtDestinationIdentiquesRefuses() {
        assertNotNull(validate("from", "Fès", "to", "fes").getErrors().get(RideFields.TO));
        assertNotNull(validate("from", "Marrakech", "to", " MARRAKECH ").getErrors().get(RideFields.TO));
        assertNotNull(validate("from", "Béni Mellal", "to", "beni  mellal").getErrors().get(RideFields.TO));
    }

    @Test
    public void dateEtHeureInvalidesPasseesOuTropLointainesRefusees() {
        for (String bad : Arrays.asList("", "2026-11-15", "31/02/2026", "15/13/2026", "demain")) {
            assertNotNull(validate("date", bad).getErrors().get(RideFields.DATE));
        }
        for (String bad : Arrays.asList("", "25:00", "08:60", "8h30")) {
            assertNotNull(validate("time", bad).getErrors().get(RideFields.TIME));
        }
        assertNotNull(validate("date", "01/11/2026", "time", "11:00").getErrors().get(RideFields.DATE));
        assertNotNull(validate("date", "01/11/2026", "time", "12:00").getErrors().get(RideFields.DATE));
        assertNull(validate("date", "01/11/2026", "time", "12:01").getErrors().get(RideFields.DATE));
        assertNotNull(validate("date", "01/06/2027").getErrors().get(RideFields.DATE));
        assertNull(validate("date", "30/04/2027").getErrors().get(RideFields.DATE));
    }

    @Test
    public void placesEntre1Et8() {
        for (String bad : Arrays.asList("", "0", "9", "-1", "x", "2.5")) {
            assertNotNull("places « " + bad + " »", validate("seats", bad).getErrors().get(RideFields.SEATS));
        }
        assertNull(validate("seats", "1").getErrors().get(RideFields.SEATS));
        assertNull(validate("seats", "8").getErrors().get(RideFields.SEATS));
    }

    @Test
    public void contributionEntre0Et1000() {
        for (String bad : Arrays.asList("-1", "1001", "abc", "10.5")) {
            assertNotNull("contribution « " + bad + " »", validate("contribution", bad).getErrors().get(RideFields.CONTRIBUTION));
        }
        assertNull(validate("contribution", "0").getErrors().get(RideFields.CONTRIBUTION));
        assertNull(validate("contribution", "1000").getErrors().get(RideFields.CONTRIBUTION));
    }

    @Test
    public void longueursMaximalesDesTextes() {
        assertNotNull(validate("description", rep("d", 501)).getErrors().get(RideFields.DESCRIPTION));
        assertNull(validate("description", rep("d", 500)).getErrors().get(RideFields.DESCRIPTION));
        assertNotNull(validate("meeting", rep("m", 121)).getErrors().get(RideFields.MEETING));
        assertNotNull(validate("contact", rep("c", 61)).getErrors().get(RideFields.CONTACT));
    }

    @Test
    public void enCasDErreurAucunBrouillonNEstProduit() {
        assertNull(validate("seats", "0").getDraft());
        assertNull(validate("from", "").getDraft());
        assertNull(validate("date", "nimporte quoi").getDraft());
    }
}
