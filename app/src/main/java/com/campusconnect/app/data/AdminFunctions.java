package com.campusconnect.app.data;

import androidx.annotation.NonNull;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.functions.FirebaseFunctions;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Appel des services administratifs via l'API REST Node.js/Express (compatible forfait Firebase Spark). */
public final class AdminFunctions {
    private AdminFunctions() {}

    private static String getBaseUrl() {
        return "https://campusconnect-admin-backend.onrender.com/";
    }

    private static AdminApiService api() {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build();
        return new Retrofit.Builder()
                .baseUrl(getBaseUrl())
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(AdminApiService.class);
    }

    public static Task<Map<String, Object>> callAdmin(FirebaseFunctions ignoredFunctions, String name) {
        return callAdmin(ignoredFunctions, name, Collections.emptyMap());
    }

    public static Task<Map<String, Object>> callAdmin(FirebaseFunctions ignoredFunctions, String name, Map<String, Object> data) {
        AdminApiService s = api();
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        final TaskCompletionSource<Map<String, Object>> source = new TaskCompletionSource<>();

        if (user == null) {
            source.setException(new AdminCallException("UNAUTHENTICATED", "Connexion requise."));
            return source.getTask();
        }

        user.getIdToken(false).addOnCompleteListener(tokenTask -> {
            if (!tokenTask.isSuccessful() || tokenTask.getResult() == null || tokenTask.getResult().getToken() == null) {
                source.setException(new AdminCallException("UNAUTHENTICATED", "Impossible d'obtenir le jeton d'authentification."));
                return;
            }
            String authHeader = "Bearer " + tokenTask.getResult().getToken();
            Call<Map<String, Object>> call;

            switch (name) {
                case "adminDashboard":
                    call = s.dashboard(authHeader);
                    break;
                case "adminListUsers":
                    call = s.listUsers(authHeader, data);
                    break;
                case "setUserRole":
                    call = s.setUserRole(authHeader, data);
                    break;
                case "adminSaveContent":
                    call = s.saveContent(authHeader, data);
                    break;
                case "adminDeleteContent":
                    call = s.deleteContent(authHeader, data);
                    break;
                case "adminRideOverview":
                    call = s.rideOverview(authHeader, data);
                    break;
                case "adminEventAttendance":
                    call = s.eventAttendance(authHeader, data);
                    break;
                default:
                    source.setException(new AdminCallException("NOT_FOUND", "Fonction inconnue : " + name));
                    return;
            }

            call.enqueue(new Callback<Map<String, Object>>() {
                @Override
                public void onResponse(@NonNull Call<Map<String, Object>> call, @NonNull Response<Map<String, Object>> response) {
                    if (response.isSuccessful()) {
                        Map<String, Object> body = response.body();
                        source.setResult(body != null ? body : Collections.emptyMap());
                    } else {
                        String msg = "Opération impossible.";
                        try {
                            if (response.errorBody() != null) {
                                String errJson = response.errorBody().string();
                                if (errJson.contains("error")) {
                                    msg = errJson;
                                }
                            }
                        } catch (Exception ignored) {}
                        if (response.code() == 403 || response.code() == 401) {
                            msg = "Action réservée aux administrateurs ou session expirée.";
                        }
                        source.setException(new AdminCallException("SERVER_ERROR", msg));
                    }
                }

                @Override
                public void onFailure(@NonNull Call<Map<String, Object>> call, @NonNull Throwable t) {
                    source.setException(new AdminCallException("UNAVAILABLE", "Connexion impossible : vérifie ton réseau."));
                }
            });
        });

        return source.getTask();
    }

    public static Task<Void> deleteContent(String collection, String id) {
        Map<String, Object> data = new HashMap<>();
        data.put("collection", collection);
        data.put("id", id);
        return TaskUtils.done(callAdmin(null, "adminDeleteContent", data));
    }
}
