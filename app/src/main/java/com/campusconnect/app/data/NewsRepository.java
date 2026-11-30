package com.campusconnect.app.data;

import java.util.List;
import retrofit2.Response;

/**
 * Actualités externes (lecture seule). Ne remplace aucune donnée Firestore : voir « source de vérité » dans docs/API_REST.md.
 *
 * NOTE MIGRATION : l'ancienne fonction {@code suspend} est devenue un appel BLOQUANT (Call.execute()) :
 * à appeler depuis un thread d'arrière-plan (ExecutorService / Dispatchers.IO), jamais depuis le thread principal.
 */
public final class NewsRepository {
    /** Remplace le paramètre fonctionnel Kotlin {@code (String) -> CampusApi}. */
    public interface ApiFactory {
        CampusApi create(String baseUrl);
    }

    private final RestConfig config;
    private final ApiFactory apiFactory;

    public NewsRepository() {
        this(RestClient.getConfig());
    }

    public NewsRepository(RestConfig config) {
        this(config, new ApiFactory() {
            @Override public CampusApi create(String baseUrl) { return RestClient.api(baseUrl); }
        });
    }

    public NewsRepository(RestConfig config, ApiFactory apiFactory) {
        this.config = config;
        this.apiFactory = apiFactory;
    }

    public ApiResult<NewsMapping> load() {
        return load(10);
    }

    public ApiResult<NewsMapping> load(int limit) {
        if (!(config instanceof RestConfig.Ready)) return new ApiResult.Failure<NewsMapping>(ApiErrors.notConfigured);
        RestConfig.Ready ready = (RestConfig.Ready) config;
        try {
            Response<List<NewsDto>> response = apiFactory.create(ready.getBaseUrl())
                    .news(Math.max(1, Math.min(NewsMapper.MAX_ITEMS, limit))).execute();
            if (response.isSuccessful()) {
                return new ApiResult.Success<NewsMapping>(NewsMapper.map(response.body()));   // 204 ou corps vide : liste vide
            }
            return new ApiResult.Failure<NewsMapping>(ApiErrors.fromHttp(response.code()));
        } catch (Exception e) {
            return new ApiResult.Failure<NewsMapping>(ApiErrors.fromThrowable(e));
        }
    }
}
