package com.campusconnect.app.data;

import java.util.List;
import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

/**
 * Seul endpoint REST prévu (voir docs/API_REST.md) : GET {base}v1/news?limit=N → [{"title": "...", "url": "https://..."}].
 * Response<T> (via Call.execute()) permet de traiter 204 / corps vide / codes HTTP sans exception.
 */
public interface CampusApi {
    @GET("v1/news")
    Call<List<NewsDto>> news(@Query("limit") int limit);
}
