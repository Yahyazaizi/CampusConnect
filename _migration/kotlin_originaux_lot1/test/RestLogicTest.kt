package com.campusconnect.app.data

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestLogicTest {
    private fun ready(raw: String?, debug: Boolean = false) = RestConfigParser.parse(raw, debug) as? RestConfig.Ready
    private fun invalid(raw: String, debug: Boolean = false) = RestConfigParser.parse(raw, debug) is RestConfig.Invalid

    @Test
    fun `configuration vide ou absente - integration desactivee sans erreur`() {
        assertEquals(RestConfig.NotConfigured, RestConfigParser.parse(null, false))
        assertEquals(RestConfig.NotConfigured, RestConfigParser.parse("", true))
        assertEquals(RestConfig.NotConfigured, RestConfigParser.parse("   ", false))
    }

    @Test
    fun `url fictives refusees - exemple, placeholders, domaines reserves`() {
        for (u in listOf("https://your-backend.example.com/api/", "https://example.com/", "https://api.example.org", "https://monsite.test/", "https://x.invalid/",
            "https://votre-backend.univ.ma/", "https://changeme.univ.ma/", "https://todo.univ.ma/", "https://api.localhost/")) {
            assertTrue(u, invalid(u))
            assertTrue(u, invalid(u, debug = true))
        }
    }

    @Test
    fun `https valide - barre finale ajoutee, vrai domaine accepte`() {
        assertEquals("https://api.univ.ma/api/", ready("https://api.univ.ma/api")?.baseUrl)
        assertEquals("https://api.univ.ma/api/", ready("  https://API.univ.ma/api/ ".trim().lowercase())?.baseUrl)
        assertEquals("https://api.univ.ma:8443/v1/", ready("https://api.univ.ma:8443/v1")?.baseUrl)
    }

    @Test
    fun `http refuse en production et accepte en debug seulement vers la machine locale`() {
        assertTrue(invalid("http://api.univ.ma/"))
        assertTrue(invalid("http://10.0.2.2:8080/api/", debug = false))
        assertTrue(invalid("https://localhost/", debug = false))        // hôte local interdit en production, même en https
        assertTrue(invalid("http://api.univ.ma/", debug = true))          // pas de http vers un vrai domaine, même en debug
        assertEquals("http://10.0.2.2:8080/api/", ready("http://10.0.2.2:8080/api/", debug = true)?.baseUrl)
        assertEquals("http://localhost:3000/", ready("http://localhost:3000", debug = true)?.baseUrl)
    }

    @Test
    fun `secrets et formes dangereuses refuses`() {
        assertTrue(invalid("https://admin:motdepasse@api.univ.ma/"))
        assertTrue(invalid("https://api.univ.ma/?apiKey=abc"))
        assertTrue(invalid("https://api.univ.ma/#frag"))
        assertTrue(invalid("ftp://api.univ.ma/"))
        assertTrue(invalid("javascript:alert(1)"))
        assertTrue(invalid("api.univ.ma"))
        assertTrue(invalid("https:///chemin"))
        assertTrue(invalid("https://serveur/"))                           // hôte sans point
        assertTrue(invalid("https://api.univ.ma/" + "a".repeat(200)))
        assertTrue(invalid("https://api univ.ma/"))
    }

    @Test
    fun `erreurs http - messages sobres et reessayables seulement si utile`() {
        assertEquals(ApiErrorKind.UNAUTHORIZED, ApiErrors.fromHttp(401).kind)
        assertEquals(ApiErrorKind.FORBIDDEN, ApiErrors.fromHttp(403).kind)
        assertEquals(ApiErrorKind.NOT_FOUND, ApiErrors.fromHttp(404).kind)
        assertEquals(ApiErrorKind.TIMEOUT, ApiErrors.fromHttp(408).kind)
        assertEquals(ApiErrorKind.RATE_LIMITED, ApiErrors.fromHttp(429).kind)
        for (c in listOf(500, 502, 503, 504, 599)) { assertEquals(ApiErrorKind.SERVER, ApiErrors.fromHttp(c).kind); assertTrue(ApiErrors.fromHttp(c).retryable) }
        for (c in listOf(401, 403, 404, 400, 418)) assertFalse(ApiErrors.fromHttp(c).retryable)
        assertEquals(ApiErrorKind.UNKNOWN, ApiErrors.fromHttp(418).kind)
        assertEquals(503, ApiErrors.fromHttp(503).httpCode)
    }

    @Test
    fun `erreurs reseau - delai, hote introuvable, connexion refusee, reponse illisible`() {
        assertEquals(ApiErrorKind.TIMEOUT, ApiErrors.fromThrowable(SocketTimeoutException("timeout")).kind)
        assertEquals(ApiErrorKind.NETWORK, ApiErrors.fromThrowable(UnknownHostException("x")).kind)
        assertEquals(ApiErrorKind.NETWORK, ApiErrors.fromThrowable(ConnectException("refused")).kind)
        assertEquals(ApiErrorKind.NETWORK, ApiErrors.fromThrowable(IOException("reset")).kind)
        assertEquals(ApiErrorKind.BAD_RESPONSE, ApiErrors.fromThrowable(IllegalArgumentException("bad")).kind)
        assertEquals(ApiErrorKind.UNKNOWN, ApiErrors.fromThrowable(IllegalStateException("?")).kind)
        assertTrue(ApiErrors.fromThrowable(SocketTimeoutException()).retryable)
        assertFalse(ApiErrors.fromThrowable(IllegalArgumentException()).retryable)
    }

    @Test
    fun `aucun message ne laisse de detail technique`() {
        val all = listOf(ApiErrors.notConfigured) + listOf(401, 403, 404, 408, 429, 500, 418).map { ApiErrors.fromHttp(it) } +
            listOf(SocketTimeoutException("secret-host:443"), UnknownHostException("api.interne"), IOException("java.net"), IllegalStateException("Exception")).map { ApiErrors.fromThrowable(it) }
        for (e in all) assertFalse(e.message, listOf("Exception", "java", "http", "secret", "api.interne", "okhttp", "retrofit").any { e.message.contains(it, ignoreCase = true) })
    }

    // ---------- DTO → modèle d'interface ----------

    @Test
    fun `actualites - entrees valides conservees, invalides ignorees et comptees`() {
        val r = NewsMapper.map(listOf(
            NewsDto("  Portes ouvertes ", "https://univ.ma/actu/1"), NewsDto(null, "https://univ.ma/2"), NewsDto("Sans lien", null), NewsDto("", "https://univ.ma/3"),
            NewsDto("Script", "javascript:alert(1)"), NewsDto("Intent", "intent://x"), NewsDto("Http", "http://univ.ma/4"), NewsDto("Identifiants", "https://u:p@univ.ma/5"),
            NewsDto("Sans hôte", "https:///x"), null, NewsDto("OK 2", "https://univ.ma/actu/2")
        ))
        assertEquals(listOf("Portes ouvertes", "OK 2"), r.items.map { it.title })
        assertEquals(9, r.dropped)
    }

    @Test
    fun `actualites - doublons, bornes et reponses vides`() {
        val dup = NewsMapper.map(listOf(NewsDto("A", "https://univ.ma/1"), NewsDto("A bis", "https://univ.ma/1")))
        assertEquals(1, dup.items.size); assertEquals(1, dup.dropped)
        val many = NewsMapper.map((1..50).map { NewsDto("t$it", "https://univ.ma/$it") })
        assertEquals(NewsMapper.MAX_ITEMS, many.items.size); assertEquals(30, many.dropped)
        assertEquals(NewsMapper.TITLE_MAX, NewsMapper.map(listOf(NewsDto("x".repeat(500), "https://univ.ma/1"))).items[0].title.length)
        assertEquals(NewsMapping(emptyList(), 0), NewsMapper.map(null))
        assertEquals(NewsMapping(emptyList(), 0), NewsMapper.map(emptyList()))
    }
}
