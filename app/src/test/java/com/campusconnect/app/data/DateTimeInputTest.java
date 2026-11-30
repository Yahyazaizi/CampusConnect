package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.Test;

/**
 * Analyse stricte des dates/heures saisies dans les formulaires Événements et Covoiturage.
 * Partagée par EventLogic et RideLogic : une régression ici casserait silencieusement
 * la création d'événements ET de trajets.
 */
public class DateTimeInputTest {
    private final ZoneId zone = ZoneId.of("Europe/Paris");

    @Test
    public void dateEtHeureValidesSontAccepteesEtConverties() {
        ParsedStart r = DateTimeInput.parse("15/12/2026", "14:30", zone);
        assertNull(r.getDateError());
        assertNull(r.getTimeError());
        assertNotNull(r.getMillis());
        long expected = LocalDateTime.of(2026, 12, 15, 14, 30).atZone(zone).toInstant().toEpochMilli();
        assertEquals(Long.valueOf(expected), r.getMillis());
    }

    @Test
    public void dateInexistanteEstRefusee31Fevrier() {
        ParsedStart r = DateTimeInput.parse("31/02/2026", "10:00", zone);
        assertNotNull(r.getDateError());
        assertNull(r.getTimeError());
        assertNull(r.getMillis());
    }

    @Test
    public void heureInvalideEstRefusee() {
        ParsedStart r1 = DateTimeInput.parse("15/12/2026", "25:00", zone);
        assertNotNull(r1.getTimeError());
        assertNull(r1.getMillis());
        ParsedStart r2 = DateTimeInput.parse("15/12/2026", "10:75", zone);
        assertNotNull(r2.getTimeError());
        assertNull(r2.getMillis());
    }

    @Test
    public void formatIncorrectEstRefuse() {
        assertNotNull(DateTimeInput.parse("2026-12-15", "10:00", zone).getDateError());
        assertNotNull(DateTimeInput.parse("15-12-2026", "10:00", zone).getDateError());
        assertNotNull(DateTimeInput.parse("quinze/douze/2026", "10:00", zone).getDateError());
        assertNotNull(DateTimeInput.parse("15/12/2026", "dix heures", zone).getTimeError());
    }

    @Test
    public void champsVidesSontRefuses() {
        ParsedStart r = DateTimeInput.parse("", "", zone);
        assertNotNull(r.getDateError());
        assertNotNull(r.getTimeError());
        assertNull(r.getMillis());
    }

    @Test
    public void anneeBissextileAccepteLe29FevrierAnneeNormaleLeRefuse() {
        assertNull(DateTimeInput.parse("29/02/2024", "09:00", zone).getDateError()); // 2024 bissextile
        assertNotNull(DateTimeInput.parse("29/02/2023", "09:00", zone).getDateError()); // 2023 non bissextile
    }

    @Test
    public void lesEspacesAutourDeLaSaisieSontToleres() {
        ParsedStart r = DateTimeInput.parse("  15/12/2026 ", " 14:30 ", zone);
        assertNull(r.getDateError());
        assertNull(r.getTimeError());
        assertNotNull(r.getMillis());
    }

    @Test
    public void uneErreurDeDateNEmpechePasDeDetecterAussiUneErreurDHeure() {
        ParsedStart r = DateTimeInput.parse("31/02/2026", "25:00", zone);
        assertNotNull(r.getDateError());
        assertNotNull(r.getTimeError());
        assertNull(r.getMillis());
    }

    @Test
    public void desFuseauxDifferentsDonnentDesInstantsDifferentsPourLaMemeSaisieLocale() {
        long paris = DateTimeInput.parse("15/12/2026", "14:30", ZoneId.of("Europe/Paris")).getMillis();
        long utc = DateTimeInput.parse("15/12/2026", "14:30", ZoneId.of("UTC")).getMillis();
        assertTrue(paris != utc);
    }

    @Test
    public void minuitEt23h59SontDesHeuresLimitesValides() {
        assertNull(DateTimeInput.parse("15/12/2026", "00:00", zone).getTimeError());
        assertNull(DateTimeInput.parse("15/12/2026", "23:59", zone).getTimeError());
    }
}
