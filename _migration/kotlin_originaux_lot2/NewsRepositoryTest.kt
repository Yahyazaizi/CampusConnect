package com.campusconnect.app.data

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Teste le vrai client Retrofit/OkHttp contre un faux serveur local (aucun backend réel n'existe). */
class NewsRepositoryTest {
    private lateinit var server: MockWebServer
    private val fastClient = OkHttpClient.Builder().connectTimeout(1, TimeUnit.SECONDS).readTimeout(300, TimeUnit.MILLISECONDS).callTimeout(2, TimeUnit.SECONDS).build()

    @Before fun start() { server = MockWebServer(); server.start() }
    @After fun stop() { runCatching { server.shutdown() } }

    private fun repo() = NewsRepository(RestConfig.Ready(server.url("/api/").toString()), { RestClient.api(it, fastClient) })
    private fun load() = runBlocking { repo().load() }
    private fun failure(r: ApiResult<*>) = (r as ApiResult.Failure<*>).error
    private fun json(body: String, code: Int = 200) = MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    @Test fun `200 - actualites mappees, entrees invalides ignorees`() {
        server.enqueue(json("""[{"title":"A","url":"https://univ.ma/1"},{"title":"B","url":"javascript:x"},{"url":"https://univ.ma/3"},null]"""))
        val r = load() as ApiResult.Success<NewsMapping>
        assertEquals(listOf("A"), r.value.items.map { it.title }); assertEquals(3, r.value.dropped)
    }

    @Test fun `requete - chemin versionne, limite bornee, aucun en-tete secret ni cookie`() {
        server.enqueue(json("[]"))
        runBlocking { repo().load(limit = 999) }
        val req = server.takeRequest()
        assertEquals("/api/v1/news?limit=20", req.path)
        assertNull(req.getHeader("Authorization")); assertNull(req.getHeader("Cookie")); assertNull(req.getHeader("X-Api-Key"))
    }

    @Test fun `reponses vides - liste vide, 204 et corps null sont des succes`() {
        server.enqueue(json("[]")); server.enqueue(MockResponse().setResponseCode(204)); server.enqueue(json("null"))
        repeat(3) { assertEquals(0, (load() as ApiResult.Success<NewsMapping>).value.items.size) }
    }

    @Test fun `erreurs http - 401, 404, 429, 500`() {
        for ((code, kind, retry) in listOf(Triple(401, ApiErrorKind.UNAUTHORIZED, false), Triple(404, ApiErrorKind.NOT_FOUND, false), Triple(429, ApiErrorKind.RATE_LIMITED, true), Triple(500, ApiErrorKind.SERVER, true))) {
            server.enqueue(json("""{"detail":"secret interne"}""", code))
            val e = failure(load())
            assertEquals(kind, e.kind); assertEquals(retry, e.retryable); assertTrue(!e.message.contains("secret"))
        }
    }

    @Test fun `json illisible - reponse invalide sans plantage`() {
        server.enqueue(json("{pas du json"))
        server.enqueue(json("""{"title":"objet au lieu d'un tableau"}"""))
        assertEquals(ApiErrorKind.BAD_RESPONSE, failure(load()).kind)
        assertEquals(ApiErrorKind.BAD_RESPONSE, failure(load()).kind)
    }

    @Test fun `delai depasse - timeout reessayable`() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val e = failure(load())
        assertEquals(ApiErrorKind.TIMEOUT, e.kind); assertTrue(e.retryable)
    }

    @Test fun `serveur arrete - erreur reseau reessayable`() {
        val url = server.url("/api/").toString(); server.shutdown()
        val e = failure(runBlocking { NewsRepository(RestConfig.Ready(url), { RestClient.api(it, fastClient) }).load() })
        assertEquals(ApiErrorKind.NETWORK, e.kind); assertTrue(e.retryable)
    }

    @Test fun `non configure - aucune requete envoyee`() {
        val r = runBlocking { NewsRepository(RestConfig.NotConfigured).load() }
        assertEquals(ApiErrorKind.NOT_CONFIGURED, failure(r).kind)
        assertEquals(0, server.requestCount)
        assertEquals(ApiErrorKind.NOT_CONFIGURED, failure(runBlocking { NewsRepository(RestConfig.Invalid("x")).load() }).kind)
    }
}
