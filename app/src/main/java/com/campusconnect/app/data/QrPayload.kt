package com.campusconnect.app.data

/**
 * Contenu du QR code de présence : `ccqr1:` + un jeton ALÉATOIRE de 192 bits (32 caractères base64url).
 *
 * Le QR ne contient volontairement ni identifiant d'étudiant, ni identifiant d'événement, ni nom :
 * un QR photographié ne révèle rien, et son contenu n'est jamais une preuve de présence. Le jeton n'est qu'une
 * clé de recherche : c'est le serveur qui vérifie (organisateur, événement, inscription, jeton actif, non rejoué).
 * Isolé ici pour être testable sans Android ni Firebase.
 */
object QrPayload {
    private const val PREFIX = "ccqr1:"
    private val TOKEN = Regex("^[A-Za-z0-9_-]{32}$")

    fun encode(token: String): String {
        require(TOKEN.matches(token)) { "Jeton invalide" }
        return PREFIX + token
    }

    /** Retourne le jeton, ou null si le contenu scanné n'est pas un QR CampusConnect bien formé. */
    fun parse(content: String): String? {
        val text = content.trim()
        if (!text.startsWith(PREFIX)) return null
        val token = text.removePrefix(PREFIX)
        return if (TOKEN.matches(token)) token else null
    }
}
