package com.campusconnect.app.data

import java.io.IOException
import java.net.URI
import java.net.SocketTimeoutException

// Logique pure de l'intégration REST (testable sans Android ni réseau).
// ÉTAT RÉEL : aucun backend REST n'existe dans ce projet (les Cloud Functions sont des fonctions « callable », pas des
// endpoints HTTP). Le seul client REST prévu est GET v1/news ; il reste INACTIF tant qu'une URL valide n'est pas configurée.
// Voir docs/API_REST.md. Aucun secret dans l'application : l'URL n'est pas un secret, aucune clé n'est embarquée.

/** Configuration de l'URL de base : jamais d'appel réseau si elle n'est pas valide. */
sealed interface RestConfig {
    data object NotConfigured : RestConfig
    data class Invalid(val reason: String) : RestConfig
    data class Ready(val baseUrl: String) : RestConfig
}

object RestConfigParser {
    private val LOCAL_DEBUG_HOSTS = setOf("10.0.2.2", "localhost", "127.0.0.1")
    private val FAKE_SUFFIXES = listOf("example.com", "example.org", "example.net", ".test", ".invalid", ".example", ".localhost")
    private val FAKE_WORDS = listOf("your-backend", "votre-backend", "changeme", "change-me", "todo", "placeholder", "xxx")

    /** @param isDebug autorise http:// uniquement vers l'émulateur / la machine locale (jamais en production). */
    fun parse(raw: String?, isDebug: Boolean): RestConfig {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return RestConfig.NotConfigured
        if (text.length > 200) return RestConfig.Invalid("URL trop longue.")
        val uri = try { URI(text) } catch (e: Exception) { return RestConfig.Invalid("URL illisible.") }
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase() ?: return RestConfig.Invalid("Hôte manquant.")
        if (uri.userInfo != null) return RestConfig.Invalid("Identifiants interdits dans l'URL (secret exposé).")
        if (uri.rawQuery != null || uri.rawFragment != null) return RestConfig.Invalid("Ni paramètres ni fragment dans l'URL de base.")
        if (host in LOCAL_DEBUG_HOSTS) {
            if (!isDebug) return RestConfig.Invalid("Hôte local interdit en production.")
        } else if (FAKE_SUFFIXES.any { host == it.trimStart('.') || host.endsWith(it) } || FAKE_WORDS.any { host.contains(it) }) {
            return RestConfig.Invalid("URL fictive : remplace-la par celle d'un vrai backend.")
        }
        when (scheme) {
            "https" -> Unit
            "http" -> if (!(isDebug && host in LOCAL_DEBUG_HOSTS)) return RestConfig.Invalid("HTTPS obligatoire (http n'est toléré qu'en debug vers 10.0.2.2/localhost).")
            else -> return RestConfig.Invalid("Schéma non pris en charge.")
        }
        if (host !in LOCAL_DEBUG_HOSTS && !host.contains('.')) return RestConfig.Invalid("Nom d'hôte incomplet.")
        val normalized = if (text.endsWith("/")) text else "$text/"
        return RestConfig.Ready(normalized)
    }
}

enum class ApiErrorKind { NOT_CONFIGURED, NETWORK, TIMEOUT, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, RATE_LIMITED, SERVER, BAD_RESPONSE, UNKNOWN }

data class ApiError(val kind: ApiErrorKind, val message: String, val retryable: Boolean, val httpCode: Int? = null)

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

object ApiErrors {
    val notConfigured = ApiError(ApiErrorKind.NOT_CONFIGURED, "Service non configuré.", retryable = false)

    /** Messages sans détail technique (ni URL, ni nom de classe, ni corps de réponse). */
    fun fromHttp(code: Int): ApiError = when (code) {
        401 -> ApiError(ApiErrorKind.UNAUTHORIZED, "Session expirée : reconnecte-toi.", false, code)
        403 -> ApiError(ApiErrorKind.FORBIDDEN, "Accès refusé.", false, code)
        404 -> ApiError(ApiErrorKind.NOT_FOUND, "Contenu introuvable.", false, code)
        408 -> ApiError(ApiErrorKind.TIMEOUT, "Le serveur met trop de temps à répondre. Réessaie.", true, code)
        429 -> ApiError(ApiErrorKind.RATE_LIMITED, "Trop de demandes : patiente un instant.", true, code)
        in 500..599 -> ApiError(ApiErrorKind.SERVER, "Le service est momentanément indisponible. Réessaie plus tard.", true, code)
        else -> ApiError(ApiErrorKind.UNKNOWN, "Réponse inattendue du service.", false, code)
    }

    fun fromThrowable(t: Throwable): ApiError = when {
        t is SocketTimeoutException -> ApiError(ApiErrorKind.TIMEOUT, "Le serveur met trop de temps à répondre. Réessaie.", true)
        t is IOException -> ApiError(ApiErrorKind.NETWORK, "Connexion impossible : vérifie ton réseau.", true)
        t.javaClass.name.startsWith("com.google.gson") || t is IllegalArgumentException || (t is IllegalStateException && (t.message?.contains("Expected", ignoreCase = true) == true || t.stackTrace.any { it.className.startsWith("com.google.gson") })) ->
            ApiError(ApiErrorKind.BAD_RESPONSE, "Réponse du service illisible.", false)
        else -> ApiError(ApiErrorKind.UNKNOWN, "Erreur inattendue.", true)
    }
}

/** Contrat JSON de GET v1/news (tous les champs nullables : on ne fait pas confiance au serveur). */
data class NewsDto(val title: String? = null, val url: String? = null)

/** Modèle d'interface : toujours valide, lien https garanti. */
data class NewsItem(val title: String, val url: String)

data class NewsMapping(val items: List<NewsItem>, val dropped: Int)

object NewsMapper {
    const val MAX_ITEMS = 20
    const val TITLE_MAX = 120

    private fun safeUrl(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text.length > 500) return null
        val uri = try { URI(text) } catch (e: Exception) { return null }
        return text.takeIf { uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() && uri.userInfo == null }
    }

    /** Entrées invalides ignorées (comptées), doublons d'URL retirés, liste bornée. Une réponse nulle ou vide donne une liste vide. */
    fun map(dtos: List<NewsDto?>?): NewsMapping {
        val out = LinkedHashMap<String, NewsItem>()
        var dropped = 0
        for (d in dtos.orEmpty()) {
            val title = d?.title?.trim().orEmpty().take(TITLE_MAX)
            val url = safeUrl(d?.url)
            if (title.isEmpty() || url == null || url in out) { dropped++; continue }
            if (out.size < MAX_ITEMS) out[url] = NewsItem(title, url) else dropped++
        }
        return NewsMapping(out.values.toList(), dropped)
    }
}
