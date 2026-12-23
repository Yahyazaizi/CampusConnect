package com.campusconnect.app.data;

import java.util.Map;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;

public interface AdminApiService {
    @GET("api/admin/dashboard")
    Call<Map<String, Object>> dashboard(@Header("Authorization") String authHeader);

    @POST("api/admin/users")
    Call<Map<String, Object>> listUsers(@Header("Authorization") String authHeader, @Body Map<String, Object> body);

    @POST("api/admin/role")
    Call<Map<String, Object>> setUserRole(@Header("Authorization") String authHeader, @Body Map<String, Object> body);

    @POST("api/admin/content")
    Call<Map<String, Object>> saveContent(@Header("Authorization") String authHeader, @Body Map<String, Object> body);

    @POST("api/admin/delete")
    Call<Map<String, Object>> deleteContent(@Header("Authorization") String authHeader, @Body Map<String, Object> body);

    @POST("api/admin/ride-overview")
    Call<Map<String, Object>> rideOverview(@Header("Authorization") String authHeader, @Body Map<String, Object> body);

    @POST("api/admin/event-attendance")
    Call<Map<String, Object>> eventAttendance(@Header("Authorization") String authHeader, @Body Map<String, Object> body);
}
