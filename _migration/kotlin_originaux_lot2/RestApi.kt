package com.campusconnect.app.data

import com.campusconnect.app.BuildConfig
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Seul endpoint REST prévu (voir docs/API_REST.md) : GET {base}v1/news?limit=N → [{"title": "...", "url": "https://..."}].
 * Response<T> permet de traiter 204 / corps vide / codes HTTP sans exception.
 */
interface CampusApi {
    @GET("v1/news")
    suspend fun news(@Query("limit") limit: Int): Response<List<NewsDto>>
}

object RestClient {
    /** URL fixée à la compilation (propriété Gradle campus.restBaseUrl) : vide par défaut = intégration inactive. */
    val config: RestConfig by lazy { RestConfigParser.parse(BuildConfig.REST_BASE_URL, BuildConfig.DEBUG) }

    /** Aucun intercepteur : ni journal des requêtes, ni en-tête secret. */
    fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    fun api(baseUrl: String, client: OkHttpClient = defaultHttpClient()): CampusApi =
        Retrofit.Builder().baseUrl(baseUrl).client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build().create(CampusApi::class.java)
}

/** Actualités externes (lecture seule). Ne remplace aucune donnée Firestore : voir « source de vérité » dans docs/API_REST.md. */
class NewsRepository(
    private val config: RestConfig = RestClient.config,
    private val apiFactory: (String) -> CampusApi = { RestClient.api(it) }
) {
    suspend fun load(limit: Int = 10): ApiResult<NewsMapping> {
        val ready = config as? RestConfig.Ready ?: return ApiResult.Failure<NewsMapping>(ApiErrors.notConfigured)
        return try {
            val response = apiFactory(ready.baseUrl).news(limit.coerceIn(1, NewsMapper.MAX_ITEMS))
            if (response.isSuccessful) ApiResult.Success<NewsMapping>(NewsMapper.map(response.body()))   // 204 ou corps vide : liste vide
            else ApiResult.Failure<NewsMapping>(ApiErrors.fromHttp(response.code()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Failure<NewsMapping>(ApiErrors.fromThrowable(e))
        }
    }
}
