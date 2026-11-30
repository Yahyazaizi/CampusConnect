package com.campusconnect.app.data;

import com.campusconnect.app.BuildConfig;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class RestClient {
    private RestClient() {}

    private static volatile RestConfig config;

    /** URL fixée à la compilation (propriété Gradle campus.restBaseUrl) : vide par défaut = intégration inactive. */
    public static RestConfig getConfig() {
        RestConfig c = config;
        if (c == null) {
            synchronized (RestClient.class) {
                c = config;
                if (c == null) {
                    c = RestConfigParser.parse(BuildConfig.REST_BASE_URL, BuildConfig.DEBUG);
                    config = c;
                }
            }
        }
        return c;
    }

    /** Aucun intercepteur : ni journal des requêtes, ni en-tête secret. */
    public static OkHttpClient defaultHttpClient() {
        return new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .callTimeout(20, TimeUnit.SECONDS)
                .build();
    }

    public static CampusApi api(String baseUrl) {
        return api(baseUrl, defaultHttpClient());
    }

    public static CampusApi api(String baseUrl, OkHttpClient client) {
        return new Retrofit.Builder().baseUrl(baseUrl).client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build().create(CampusApi.class);
    }
}
