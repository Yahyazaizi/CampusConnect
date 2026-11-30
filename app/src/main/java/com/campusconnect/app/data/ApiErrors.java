package com.campusconnect.app.data;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.Locale;

public final class ApiErrors {
    private ApiErrors() {}

    public static final ApiError notConfigured = new ApiError(ApiErrorKind.NOT_CONFIGURED, "Service non configuré.", false);

    /** Messages sans détail technique (ni URL, ni nom de classe, ni corps de réponse). */
    public static ApiError fromHttp(int code) {
        switch (code) {
            case 401: return new ApiError(ApiErrorKind.UNAUTHORIZED, "Session expirée : reconnecte-toi.", false, code);
            case 403: return new ApiError(ApiErrorKind.FORBIDDEN, "Accès refusé.", false, code);
            case 404: return new ApiError(ApiErrorKind.NOT_FOUND, "Contenu introuvable.", false, code);
            case 408: return new ApiError(ApiErrorKind.TIMEOUT, "Le serveur met trop de temps à répondre. Réessaie.", true, code);
            case 429: return new ApiError(ApiErrorKind.RATE_LIMITED, "Trop de demandes : patiente un instant.", true, code);
            default:
                if (code >= 500 && code <= 599) {
                    return new ApiError(ApiErrorKind.SERVER, "Le service est momentanément indisponible. Réessaie plus tard.", true, code);
                }
                return new ApiError(ApiErrorKind.UNKNOWN, "Réponse inattendue du service.", false, code);
        }
    }

    public static ApiError fromThrowable(Throwable t) {
        if (t instanceof SocketTimeoutException) {
            return new ApiError(ApiErrorKind.TIMEOUT, "Le serveur met trop de temps à répondre. Réessaie.", true);
        }
        if (t instanceof IOException) {
            return new ApiError(ApiErrorKind.NETWORK, "Connexion impossible : vérifie ton réseau.", true);
        }
        if (t.getClass().getName().startsWith("com.google.gson") || t instanceof IllegalArgumentException
                || (t instanceof IllegalStateException && (containsExpected(t.getMessage()) || fromGson(t)))) {
            return new ApiError(ApiErrorKind.BAD_RESPONSE, "Réponse du service illisible.", false);
        }
        return new ApiError(ApiErrorKind.UNKNOWN, "Erreur inattendue.", true);
    }

    private static boolean containsExpected(String message) {
        return message != null && message.toLowerCase(Locale.ROOT).contains("expected");
    }

    private static boolean fromGson(Throwable t) {
        for (StackTraceElement e : t.getStackTrace()) if (e.getClassName().startsWith("com.google.gson")) return true;
        return false;
    }
}
