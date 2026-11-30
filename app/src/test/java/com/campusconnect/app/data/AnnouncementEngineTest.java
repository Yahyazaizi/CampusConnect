package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class AnnouncementEngineTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final long DAY = 86_400_000L;
    private static final Map<String, AnnouncementState> NO_STATES = Collections.emptyMap();

    /** Annonce de test ; options (clé, valeur) : title, body, category, priority, ageDays, expiresInDays, author. */
    private static Announcement ann(String id, String... kv) {
        Map<String, String> o = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) o.put(kv[i], kv[i + 1]);
        long ageDays = o.containsKey("ageDays") ? Long.parseLong(o.get("ageDays")) : 0;
        Announcement a = new Announcement();
        a.setId(id);
        a.setTitle(o.containsKey("title") ? o.get("title") : "Titre " + id);
        a.setBody(o.containsKey("body") ? o.get("body") : "Contenu " + id);
        a.setCategory(o.containsKey("category") ? o.get("category") : "GENERAL");
        a.setPriority(o.containsKey("priority") ? o.get("priority") : "NORMALE");
        a.setCreatedAt(new Timestamp(new Date(NOW - ageDays * DAY)));
        a.setExpiresAt(o.containsKey("expiresInDays") ? new Timestamp(new Date(NOW + Long.parseLong(o.get("expiresInDays")) * DAY)) : null);
        a.setAuthorId("u1");
        a.setAuthorName(o.containsKey("author") ? o.get("author") : "Admin");
        return a;
    }

    private static List<String> ids(List<Announcement> list) {
        List<String> out = new ArrayList<>();
        for (Announcement a : list) out.add(a.getId());
        return out;
    }

    private static List<String> search(List<Announcement> list, String t) {
        return ids(AnnouncementEngine.visible(list, NO_STATES, new AnnouncementQuery(t, null, AnnouncementMode.ALL), NOW));
    }

    @Test
    public void lesPlusRecentesSontEnPremier() {
        List<Announcement> list = Arrays.asList(ann("vieille", "ageDays", "10"), ann("recente", "ageDays", "0"), ann("moyenne", "ageDays", "3"));
        assertEquals(Arrays.asList("recente", "moyenne", "vieille"), ids(AnnouncementEngine.sortNewestFirst(list)));
    }

    @Test
    public void fusionDePagesSansDoublonLaVersionRecenteDeLaPageLEmporte() {
        List<Announcement> old = Arrays.asList(ann("a", "title", "ancien titre", "ageDays", "1"), ann("b", "ageDays", "2"));
        List<Announcement> incoming = Arrays.asList(ann("a", "title", "nouveau titre", "ageDays", "1"), ann("c", "ageDays", "3"));
        List<Announcement> merged = AnnouncementEngine.merge(old, incoming);
        assertEquals(Arrays.asList("a", "b", "c"), ids(merged));
        String title = null;
        for (Announcement a : merged) if (a.getId().equals("a")) title = a.getTitle();
        assertEquals("nouveau titre", title);
    }

    @Test
    public void uneAncienneAnnonceSansNouveauxChampsRecoitLesValeursParDefaut() {
        Announcement legacy = new Announcement();
        legacy.setId("old");
        legacy.setTitle("Ancienne");
        legacy.setBody("Texte");
        legacy.setCreatedAt(new Timestamp(new Date(NOW)));
        assertEquals(AnnouncementCategory.GENERAL, AnnouncementCategory.from(legacy.getCategory()));
        assertEquals(AnnouncementPriority.NORMALE, AnnouncementPriority.from(legacy.getPriority()));
        assertFalse(AnnouncementEngine.isExpired(legacy, NOW));
    }

    @Test
    public void categorieEtPrioriteInconnuesRetombentSurLesValeursParDefaut() {
        assertEquals(AnnouncementCategory.GENERAL, AnnouncementCategory.from("N_IMPORTE_QUOI"));
        assertEquals(AnnouncementCategory.GENERAL, AnnouncementCategory.from(null));
        assertEquals(AnnouncementCategory.EXAMENS, AnnouncementCategory.from(" examens "));
        assertEquals(AnnouncementPriority.NORMALE, AnnouncementPriority.from("???"));
        assertEquals(AnnouncementPriority.URGENTE, AnnouncementPriority.from("urgente"));
    }

    // --- expiration ---

    @Test
    public void annonceExpireeMasqueeSaufPourLesAdmins() {
        List<Announcement> list = Arrays.asList(ann("ok", "expiresInDays", "2"), ann("perimee", "expiresInDays", "-1"), ann("sans"));
        List<Announcement> student = AnnouncementEngine.visible(list, NO_STATES, new AnnouncementQuery(), NOW);
        assertEquals(new HashSet<>(Arrays.asList("ok", "sans")), new HashSet<>(ids(student)));
        List<Announcement> admin = AnnouncementEngine.visible(list, NO_STATES, new AnnouncementQuery(), NOW, true);
        assertEquals(3, admin.size());
    }

    @Test
    public void uneAnnonceExpireExactementALInstantDExpiration() {
        Announcement a = ann("x");
        a.setExpiresAt(new Timestamp(new Date(NOW)));
        assertTrue(AnnouncementEngine.isExpired(a, NOW));
        assertFalse(AnnouncementEngine.isExpired(a, NOW - 1));
    }

    // --- recherche ---

    @Test
    public void rechercheInsensibleALaCasseEtAuxAccents() {
        List<Announcement> list = Arrays.asList(
                ann("a", "title", "Calendrier des examens", "body", "Session de rattrapage"),
                ann("b", "title", "Inscription", "body", "Dossier à déposer"));
        assertEquals(Arrays.asList("a"), search(list, "EXAMENS"));
        assertEquals(Arrays.asList("a"), search(list, "éxamens"));
        assertEquals(Arrays.asList("b"), search(list, "depose"));
        assertEquals(Arrays.asList("b"), search(list, "à déposer"));
    }

    @Test
    public void tousLesMotsDoiventEtrePresentsDansLeTitreLeContenuLAuteurOuLaCategorie() {
        List<Announcement> list = Arrays.asList(
                ann("a", "title", "Bourses", "body", "Dépôt avant vendredi", "author", "Mme Alami", "category", "SCOLARITE"),
                ann("b", "title", "Bourses", "body", "Autre chose"));
        assertEquals(Arrays.asList("a"), search(list, "bourses vendredi"));
        assertEquals(Arrays.asList("a"), search(list, "alami"));
        assertEquals(Arrays.asList("a"), search(list, "scolarite"));
        assertTrue(search(list, "bourses introuvable").isEmpty());
        assertEquals(2, search(list, "   ").size());
    }

    // --- filtres ---

    @Test
    public void filtreParCategorie() {
        List<Announcement> list = Arrays.asList(ann("a", "category", "EXAMENS"), ann("b", "category", "STAGES"), ann("ancienne", "category", ""));
        assertEquals(Arrays.asList("a"), cat(list, AnnouncementCategory.EXAMENS));
        assertEquals(Arrays.asList("b"), cat(list, AnnouncementCategory.STAGES));
        assertEquals(Arrays.asList("ancienne"), cat(list, AnnouncementCategory.GENERAL));   // sans catégorie = Général
    }

    private static List<String> cat(List<Announcement> list, AnnouncementCategory c) {
        return ids(AnnouncementEngine.visible(list, NO_STATES, new AnnouncementQuery("", c, AnnouncementMode.ALL), NOW));
    }

    private static Set<String> mode(List<Announcement> list, Map<String, AnnouncementState> states, AnnouncementMode m) {
        return new HashSet<>(ids(AnnouncementEngine.visible(list, states, new AnnouncementQuery("", null, m), NOW)));
    }

    @Test
    public void filtresNonLuesEtFavoris() {
        List<Announcement> list = Arrays.asList(ann("a"), ann("b"), ann("c"));
        Map<String, AnnouncementState> states = new HashMap<>();
        states.put("a", new AnnouncementState(true, true, null));
        states.put("b", new AnnouncementState(true, false, null));
        states.put("c", new AnnouncementState(false, true, null));
        assertEquals(new HashSet<>(Arrays.asList("c")), mode(list, states, AnnouncementMode.UNREAD));
        assertEquals(new HashSet<>(Arrays.asList("a", "c")), mode(list, states, AnnouncementMode.FAVORITES));
        assertEquals(3, mode(list, states, AnnouncementMode.ALL).size());
    }

    @Test
    public void uneAnnonceSansEtatEstNonLueEtNonFavorite() {
        List<Announcement> list = Arrays.asList(ann("nouvelle"));
        assertEquals(1, AnnouncementEngine.visible(list, NO_STATES, new AnnouncementQuery("", null, AnnouncementMode.UNREAD), NOW).size());
        assertTrue(AnnouncementEngine.visible(list, NO_STATES, new AnnouncementQuery("", null, AnnouncementMode.FAVORITES), NOW).isEmpty());
    }

    @Test
    public void compteurDeNonLuesIgnoreLesExpireesEtLesLues() {
        List<Announcement> list = Arrays.asList(ann("a"), ann("b"), ann("expiree", "expiresInDays", "-2"), ann("lue"));
        Map<String, AnnouncementState> states = new HashMap<>();
        states.put("lue", new AnnouncementState(true, false, null));
        assertEquals(2, AnnouncementEngine.unreadCount(list, states, NOW));
    }

    @Test
    public void filtresCombines() {
        List<Announcement> list = Arrays.asList(
                ann("a", "title", "Examens finaux", "category", "EXAMENS"),
                ann("b", "title", "Examens rattrapage", "category", "EXAMENS"),
                ann("c", "title", "Examens stage", "category", "STAGES"));
        AnnouncementQuery q = new AnnouncementQuery("examens", AnnouncementCategory.EXAMENS, AnnouncementMode.UNREAD);
        Map<String, AnnouncementState> states = new HashMap<>();
        states.put("a", new AnnouncementState(true, false, null));
        assertEquals(Arrays.asList("b"), ids(AnnouncementEngine.visible(list, states, q, NOW)));
    }

    // --- urgentes ---

    @Test
    public void urgentesValidesSeulementPlusRecentesDAbord() {
        List<Announcement> list = Arrays.asList(
                ann("u_ancienne", "priority", "URGENTE", "ageDays", "5"),
                ann("u_recente", "priority", "URGENTE", "ageDays", "1"),
                ann("u_expiree", "priority", "URGENTE", "expiresInDays", "-1"),
                ann("importante", "priority", "IMPORTANTE"),
                ann("normale"));
        assertEquals(Arrays.asList("u_recente", "u_ancienne"), ids(AnnouncementEngine.urgent(list, NOW)));
    }

    @Test
    public void urgentesSansDoublonQuandUneAnnonceEstDansLesDeuxListes() {
        Announcement u = ann("u", "priority", "URGENTE");
        assertEquals(Arrays.asList("u"), ids(AnnouncementEngine.urgent(Arrays.asList(u, u), NOW)));
    }

    @Test
    public void extraitDuContenu() {
        assertEquals("Court texte", AnnouncementEngine.snippet("  Court\n\n texte  "));
        String repeated = String.join("", Collections.nCopies(100, "mot "));
        String longText = AnnouncementEngine.snippet(repeated, 20);
        assertTrue(longText.endsWith("…"));
        assertTrue(longText.length() <= 21);
    }
}
