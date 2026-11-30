package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.junit.Test;

public class RestLogicTest {
    private static String ready(String raw, boolean debug) {
        RestConfig c = RestConfigParser.parse(raw, debug);
        return c instanceof RestConfig.Ready ? ((RestConfig.Ready) c).getBaseUrl() : null;
    }

    private static String ready(String raw) {
        return ready(raw, false);
    }

    private static boolean invalid(String raw, boolean debug) {
        return RestConfigParser.parse(raw, debug) instanceof RestConfig.Invalid;
    }

    private static boolean invalid(String raw) {
        return invalid(raw, false);
    }

    private static String rep(String s, int n) {
        return String.join("", Collections.nCopies(n, s));
    }

    @Test
    public void configurationVideOuAbsenteIntegrationDesactiveeSansErreur() {
        assertEquals(RestConfig.NotConfigured.INSTANCE, RestConfigParser.parse(null, false));
        assertEquals(RestConfig.NotConfigured.INSTANCE, RestConfigParser.parse("", true));
        assertEquals(RestConfig.NotConfigured.INSTANCE, RestConfigParser.parse("   ", false));
    }

    @Test
    public void urlFictivesRefuseesExemplePlaceholdersDomainesReserves() {
        for (String u : Arrays.asList("https://your-backend.example.com/api/", "https://example.com/", "https://api.example.org", "https://monsite.test/", "https://x.invalid/",
                "https://votre-backend.univ.ma/", "https://changeme.univ.ma/", "https://todo.univ.ma/", "https://api.localhost/")) {
            assertTrue(u, invalid(u));
            assertTrue(u, invalid(u, true));
        }
    }

    @Test
    public void httpsValideBarreFinaleAjouteeVraiDomaineAccepte() {
        assertEquals("https://api.univ.ma/api/", ready("https://api.univ.ma/api"));
        assertEquals("https://api.univ.ma/api/", ready("  https://API.univ.ma/api/ ".trim().toLowerCase(Locale.ROOT)));
        assertEquals("https://api.univ.ma:8443/v1/", ready("https://api.univ.ma:8443/v1"));
    }

    @Test
    public void httpRefuseEnProductionEtAccepteEnDebugSeulementVersLaMachineLocale() {
        assertTrue(invalid("http://api.univ.ma/"));
        assertTrue(invalid("http://10.0.2.2:8080/api/", false));
        assertTrue(invalid("https://localhost/", false));        // hôte local interdit en production, même en https
        assertTrue(invalid("http://api.univ.ma/", true));          // pas de http vers un vrai domaine, même en debug
        assertEquals("http://10.0.2.2:8080/api/", ready("http://10.0.2.2:8080/api/", true));
        assertEquals("http://localhost:3000/", ready("http://localhost:3000", true));
    }

    @Test
    public void secretsEtFormesDangereusesRefuses() {
        assertTrue(invalid("https://admin:motdepasse@api.univ.ma/"));
        assertTrue(invalid("https://api.univ.ma/?apiKey=abc"));
        assertTrue(invalid("https://api.univ.ma/#frag"));
        assertTrue(invalid("ftp://api.univ.ma/"));
        assertTrue(invalid("javascript:alert(1)"));
        assertTrue(invalid("api.univ.ma"));
        assertTrue(invalid("https:///chemin"));
        assertTrue(invalid("https://serveur/"));                           // hôte sans point
        assertTrue(invalid("https://api.univ.ma/" + rep("a", 200)));
        assertTrue(invalid("https://api univ.ma/"));
    }

    @Test
    public void erreursHttpMessagesSobresEtReessayablesSeulementSiUtile() {
        assertEquals(ApiErrorKind.UNAUTHORIZED, ApiErrors.fromHttp(401).getKind());
        assertEquals(ApiErrorKind.FORBIDDEN, ApiErrors.fromHttp(403).getKind());
        assertEquals(ApiErrorKind.NOT_FOUND, ApiErrors.fromHttp(404).getKind());
        assertEquals(ApiErrorKind.TIMEOUT, ApiErrors.fromHttp(408).getKind());
        assertEquals(ApiErrorKind.RATE_LIMITED, ApiErrors.fromHttp(429).getKind());
        for (int c : new int[]{500, 502, 503, 504, 599}) {
            assertEquals(ApiErrorKind.SERVER, ApiErrors.fromHttp(c).getKind());
            assertTrue(ApiErrors.fromHttp(c).getRetryable());
        }
        for (int c : new int[]{401, 403, 404, 400, 418}) assertFalse(ApiErrors.fromHttp(c).getRetryable());
        assertEquals(ApiErrorKind.UNKNOWN, ApiErrors.fromHttp(418).getKind());
        assertEquals(Integer.valueOf(503), ApiErrors.fromHttp(503).getHttpCode());
    }

    @Test
    public void erreursReseauDelaiHoteIntrouvableConnexionRefuseeReponseIllisible() {
        assertEquals(ApiErrorKind.TIMEOUT, ApiErrors.fromThrowable(new SocketTimeoutException("timeout")).getKind());
        assertEquals(ApiErrorKind.NETWORK, ApiErrors.fromThrowable(new UnknownHostException("x")).getKind());
        assertEquals(ApiErrorKind.NETWORK, ApiErrors.fromThrowable(new ConnectException("refused")).getKind());
        assertEquals(ApiErrorKind.NETWORK, ApiErrors.fromThrowable(new IOException("reset")).getKind());
        assertEquals(ApiErrorKind.BAD_RESPONSE, ApiErrors.fromThrowable(new IllegalArgumentException("bad")).getKind());
        assertEquals(ApiErrorKind.UNKNOWN, ApiErrors.fromThrowable(new IllegalStateException("?")).getKind());
        assertTrue(ApiErrors.fromThrowable(new SocketTimeoutException()).getRetryable());
        assertFalse(ApiErrors.fromThrowable(new IllegalArgumentException()).getRetryable());
    }

    @Test
    public void aucunMessageNeLaisseDeDetailTechnique() {
        List<ApiError> all = new ArrayList<>();
        all.add(ApiErrors.notConfigured);
        for (int c : new int[]{401, 403, 404, 408, 429, 500, 418}) all.add(ApiErrors.fromHttp(c));
        for (Throwable t : Arrays.<Throwable>asList(new SocketTimeoutException("secret-host:443"), new UnknownHostException("api.interne"),
                new IOException("java.net"), new IllegalStateException("Exception"))) all.add(ApiErrors.fromThrowable(t));
        for (ApiError e : all) {
            for (String bad : Arrays.asList("Exception", "java", "http", "secret", "api.interne", "okhttp", "retrofit")) {
                assertFalse(e.getMessage(), e.getMessage().toLowerCase(Locale.ROOT).contains(bad.toLowerCase(Locale.ROOT)));
            }
        }
    }

    // ---------- DTO → modèle d'interface ----------

    @Test
    public void actualitesEntreesValidesConserveesInvalidesIgnoreesEtComptees() {
        NewsMapping r = NewsMapper.map(Arrays.asList(
                new NewsDto("  Portes ouvertes ", "https://univ.ma/actu/1"), new NewsDto(null, "https://univ.ma/2"), new NewsDto("Sans lien", null), new NewsDto("", "https://univ.ma/3"),
                new NewsDto("Script", "javascript:alert(1)"), new NewsDto("Intent", "intent://x"), new NewsDto("Http", "http://univ.ma/4"), new NewsDto("Identifiants", "https://u:p@univ.ma/5"),
                new NewsDto("Sans hôte", "https:///x"), null, new NewsDto("OK 2", "https://univ.ma/actu/2")));
        List<String> titles = new ArrayList<>();
        for (NewsItem i : r.getItems()) titles.add(i.getTitle());
        assertEquals(Arrays.asList("Portes ouvertes", "OK 2"), titles);
        assertEquals(9, r.getDropped());
    }

    @Test
    public void actualitesDoublonsBornesEtReponsesVides() {
        NewsMapping dup = NewsMapper.map(Arrays.asList(new NewsDto("A", "https://univ.ma/1"), new NewsDto("A bis", "https://univ.ma/1")));
        assertEquals(1, dup.getItems().size());
        assertEquals(1, dup.getDropped());
        List<NewsDto> fifty = new ArrayList<>();
        for (int i = 1; i <= 50; i++) fifty.add(new NewsDto("t" + i, "https://univ.ma/" + i));
        NewsMapping many = NewsMapper.map(fifty);
        assertEquals(NewsMapper.MAX_ITEMS, many.getItems().size());
        assertEquals(30, many.getDropped());
        assertEquals(NewsMapper.TITLE_MAX, NewsMapper.map(Arrays.asList(new NewsDto(rep("x", 500), "https://univ.ma/1"))).getItems().get(0).getTitle().length());
        assertEquals(new NewsMapping(Collections.<NewsItem>emptyList(), 0), NewsMapper.map(null));
        assertEquals(new NewsMapping(Collections.<NewsItem>emptyList(), 0), NewsMapper.map(Collections.<NewsDto>emptyList()));
    }
}
