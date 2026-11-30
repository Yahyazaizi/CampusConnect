package com.campusconnect.app.data

import java.util.Date

/**
 * Migration des anciens profils (qui n'avaient que uid, name, email, filiere, fcmToken).
 * Ne renvoie QUE les champs manquants : rien n'est jamais écrasé ni supprimé.
 */
object ProfileMigration {

    /** « Prénom Nom Composé » -> (prénom, nom). Heuristique pour les anciens profils : 1er mot = prénom. */
    fun splitName(full: String): Pair<String, String> {
        val parts = full.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when (parts.size) {
            0 -> "" to ""
            1 -> parts[0] to ""
            else -> parts.first() to parts.drop(1).joinToString(" ")
        }
    }

    fun patchFor(
        existing: Map<String, Any?>,
        uid: String,
        email: String,
        displayName: String,
        creationMillis: Long?
    ): Map<String, Any?> {
        fun missing(key: String) = existing[key] == null
        val patch = linkedMapOf<String, Any?>()

        val baseName = (existing["name"] as? String)?.takeIf { it.isNotBlank() }
            ?: displayName.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@")
        val (prenomGuess, nomGuess) = splitName(baseName)

        if (missing("uid")) patch["uid"] = uid
        if (missing("email") && email.isNotBlank()) patch["email"] = email
        if (missing("name")) patch["name"] = baseName
        if (missing("prenom")) patch["prenom"] = prenomGuess
        if (missing("nom")) patch["nom"] = nomGuess
        if (missing("filiere")) patch["filiere"] = ""
        if (missing("anneeEtude")) patch["anneeEtude"] = 0
        if (missing("groupe")) patch["groupe"] = ""
        if (missing("photoUrl")) patch["photoUrl"] = ""
        if (missing("role")) patch["role"] = Role.ETUDIANT.name   // jamais ADMIN : voir règles + claims
        if (missing("createdAt")) patch["createdAt"] = Date(creationMillis ?: System.currentTimeMillis())
        return patch
    }
}
