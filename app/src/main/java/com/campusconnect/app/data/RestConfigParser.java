package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Logique pure de l'intégration REST (testable sans Android ni réseau).
// ÉTAT RÉEL : aucun backend REST n'existe dans ce projet (les Cloud Functions sont des fonctions « callable », pas des
// endpoints HTTP). Le seul client REST prévu est GET v1/news ; il reste INACTIF tant qu'une URL valide n'est pas configurée.
// Voir docs/API_REST.md. Aucun secret dans l'application : l'URL n'est pas un secret, aucune clé n'est embarquée.
public final class RestConfigParser {
    private RestConfigParser() {}

    private static final Set<String> LOCAL_DEBUG_HOSTS = new HashSet<>(Arrays.asList("10.0.2.2", "localhost", "127.0.0.1"));
    private static final List<String> FAKE_SUFFIXES = Arrays.asList("example.com", "example.org", "example.net", ".test", ".invalid", ".example", ".localhost");
    private static final List<String> FAKE_WORDS = Arrays.asList("your-backend", "votre-backend", "changeme", "change-me", "todo", "placeholder", "xxx");

    private static String trimStartDot(String s) {
        int i = 0;
        while (i < s.length() && s.charAt(i) == '.') i++;
        return s.substring(i);
    }

    /** @param isDebug autorise http:// uniquement vers l'émulateur / la machine locale (jamais en production). */
    public static RestConfig parse(@Nullable String raw, boolean isDebug) {
        String text = raw == null ? "" : Texts.trim(raw);
        if (text.isEmpty()) return RestConfig.NotConfigured.INSTANCE;
        if (text.length() > 200) return new RestConfig.Invalid("URL trop longue.");
        URI uri;
        try {
            uri = new URI(text);
        } catch (Exception e) {
            return new RestConfig.Invalid("URL illisible.");
        }
        String scheme = uri.getScheme() == null ? null : uri.getScheme().toLowerCase(Locale.ROOT);
        if (uri.getHost() == null) return new RestConfig.Invalid("Hôte manquant.");
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (uri.getUserInfo() != null) return new RestConfig.Invalid("Identifiants interdits dans l'URL (secret exposé).");
        if (uri.getRawQuery() != null || uri.getRawFragment() != null) return new RestConfig.Invalid("Ni paramètres ni fragment dans l'URL de base.");
        if (LOCAL_DEBUG_HOSTS.contains(host)) {
            if (!isDebug) return new RestConfig.Invalid("Hôte local interdit en production.");
        } else {
            boolean fake = false;
            for (String s : FAKE_SUFFIXES) {
                if (host.equals(trimStartDot(s)) || host.endsWith(s)) { fake = true; break; }
            }
            if (!fake) for (String w : FAKE_WORDS) if (host.contains(w)) { fake = true; break; }
            if (fake) return new RestConfig.Invalid("URL fictive : remplace-la par celle d'un vrai backend.");
        }
        if (scheme == null) return new RestConfig.Invalid("Schéma non pris en charge.");
        switch (scheme) {
            case "https":
                break;
            case "http":
                if (!(isDebug && LOCAL_DEBUG_HOSTS.contains(host))) {
                    return new RestConfig.Invalid("HTTPS obligatoire (http n'est toléré qu'en debug vers 10.0.2.2/localhost).");
                }
                break;
            default:
                return new RestConfig.Invalid("Schéma non pris en charge.");
        }
        if (!LOCAL_DEBUG_HOSTS.contains(host) && host.indexOf('.') < 0) return new RestConfig.Invalid("Nom d'hôte incomplet.");
        String normalized = text.endsWith("/") ? text : text + "/";
        return new RestConfig.Ready(normalized);
    }
}
