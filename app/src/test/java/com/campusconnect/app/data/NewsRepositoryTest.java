package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okhttp3.mockwebserver.SocketPolicy;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Teste le vrai client Retrofit/OkHttp contre un faux serveur local (aucun backend réel n'existe). */
public class NewsRepositoryTest {
    private MockWebServer server;
    private final OkHttpClient fastClient = new OkHttpClient.Builder()
            .connectTimeout(1, TimeUnit.SECONDS).readTimeout(300, TimeUnit.MILLISECONDS).callTimeout(2, TimeUnit.SECONDS).build();

    @Before
    public void start() throws Exception {
        server = new MockWebServer();
        server.start();
    }

    @After
    public void stop() {
        try {
            server.shutdown();
        } catch (Exception ignored) {
        }
    }

    private NewsRepository repo(String url) {
        return new NewsRepository(new RestConfig.Ready(url), new NewsRepository.ApiFactory() {
            @Override public CampusApi create(String baseUrl) { return RestClient.api(baseUrl, fastClient); }
        });
    }

    private ApiResult<NewsMapping> load() {
        return repo(server.url("/api/").toString()).load();
    }

    private static ApiError failure(ApiResult<?> r) {
        return ((ApiResult.Failure<?>) r).getError();
    }

    private static NewsMapping success(ApiResult<NewsMapping> r) {
        return ((ApiResult.Success<NewsMapping>) r).getValue();
    }

    private static MockResponse json(String body) {
        return json(body, 200);
    }

    private static MockResponse json(String body, int code) {
        return new MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body);
    }

    @Test
    public void reponse200ActualitesMappeesEntreesInvalidesIgnorees() {
        server.enqueue(json("[{\"title\":\"A\",\"url\":\"https://univ.ma/1\"},{\"title\":\"B\",\"url\":\"javascript:x\"},{\"url\":\"https://univ.ma/3\"},null]"));
        NewsMapping r = success(load());
        List<String> titles = new ArrayList<>();
        for (NewsItem i : r.getItems()) titles.add(i.getTitle());
        assertEquals(Arrays.asList("A"), titles);
        assertEquals(3, r.getDropped());
    }

    @Test
    public void requeteCheminVersionneLimiteBorneeAucunEnteteSecretNiCookie() throws Exception {
        server.enqueue(json("[]"));
        repo(server.url("/api/").toString()).load(999);
        RecordedRequest req = server.takeRequest();
        assertEquals("/api/v1/news?limit=20", req.getPath());
        assertNull(req.getHeader("Authorization"));
        assertNull(req.getHeader("Cookie"));
        assertNull(req.getHeader("X-Api-Key"));
    }

    @Test
    public void reponsesVidesListeVide204EtCorpsNullSontDesSucces() {
        server.enqueue(json("[]"));
        server.enqueue(new MockResponse().setResponseCode(204));
        server.enqueue(json("null"));
        for (int i = 0; i < 3; i++) assertEquals(0, success(load()).getItems().size());
    }

    @Test
    public void erreursHttp401404429500() {
        Object[][] cases = {
                {401, ApiErrorKind.UNAUTHORIZED, false}, {404, ApiErrorKind.NOT_FOUND, false},
                {429, ApiErrorKind.RATE_LIMITED, true}, {500, ApiErrorKind.SERVER, true}};
        for (Object[] c : cases) {
            server.enqueue(json("{\"detail\":\"secret interne\"}", (Integer) c[0]));
            ApiError e = failure(load());
            assertEquals(c[1], e.getKind());
            assertEquals(c[2], e.getRetryable());
            assertTrue(!e.getMessage().contains("secret"));
        }
    }

    @Test
    public void jsonIllisibleReponseInvalideSansPlantage() {
        server.enqueue(json("{pas du json"));
        server.enqueue(json("{\"title\":\"objet au lieu d'un tableau\"}"));
        assertEquals(ApiErrorKind.BAD_RESPONSE, failure(load()).getKind());
        assertEquals(ApiErrorKind.BAD_RESPONSE, failure(load()).getKind());
    }

    @Test
    public void delaiDepasseTimeoutReessayable() {
        server.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE));
        ApiError e = failure(load());
        assertEquals(ApiErrorKind.TIMEOUT, e.getKind());
        assertTrue(e.getRetryable());
    }

    @Test
    public void serveurArreteErreurReseauReessayable() throws Exception {
        String url = server.url("/api/").toString();
        server.shutdown();
        ApiError e = failure(repo(url).load());
        assertEquals(ApiErrorKind.NETWORK, e.getKind());
        assertTrue(e.getRetryable());
    }

    @Test
    public void nonConfigureAucuneRequeteEnvoyee() {
        ApiResult<NewsMapping> r = new NewsRepository(RestConfig.NotConfigured.INSTANCE).load();
        assertEquals(ApiErrorKind.NOT_CONFIGURED, failure(r).getKind());
        assertEquals(0, server.getRequestCount());
        assertEquals(ApiErrorKind.NOT_CONFIGURED, failure(new NewsRepository(new RestConfig.Invalid("x")).load()).getKind());
    }
}
