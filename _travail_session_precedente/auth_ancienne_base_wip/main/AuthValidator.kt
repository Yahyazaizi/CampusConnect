package com.campusconnect.app.data

import java.util.Locale

/** Champs des formulaires d'authentification : permet d'afficher chaque erreur sous le bon champ. */
enum class AuthField { FIRST_NAME, LAST_NAME, EMAIL, PASSWORD, CONFIRM_PASSWORD }

/** Erreurs de validation par champ, déjà rédigées en français. Une map vide signifie « formulaire valide ». */
typealias FieldErrors = Map<AuthField, String>

/**
 * Règles de validation des formulaires de connexion, d'inscription et de réinitialisation.
 * Aucune dépendance à Android ni à Firebase : testable en test unitaire JVM (comme [QrPayload]).
 */
object AuthValidator {

    const val MAX_NAME_LENGTH = 50
    const val MAX_EMAIL_LENGTH = 254

    private val WHITESPACE = Regex("\\s+")

    // Lettres de toutes les langues (accents, arabe…), espaces, tirets, apostrophes et points
    private val NAME = Regex("^[\\p{L}\\p{M}][\\p{L}\\p{M} '’.-]*$")

    // Volontairement simple : la vérification réelle est faite par Firebase. Évite surtout les fautes de frappe.
    private val EMAIL = Regex("^[A-Za-z0-9._%+'-]+@([A-Za-z0-9-]+\\.)+[A-Za-z]{2,}$")

    // --- Normalisation (appliquée avant l'envoi à Firebase et l'écriture du profil) ---

    /** Retire les espaces en trop : « ␣Jean   Pierre␣ » devient « Jean Pierre ». */
    fun normalizeName(raw: String): String = raw.trim().replace(WHITESPACE, " ")

    /** Les emails sont insensibles à la casse : on stocke toujours la forme minuscule. */
    fun normalizeEmail(raw: String): String = raw.trim().lowercase(Locale.ROOT)

    /** Nom complet affiché dans le chat et les trajets : « Prénom Nom ». */
    fun fullName(firstName: String, lastName: String): String =
        listOf(normalizeName(firstName), normalizeName(lastName))
            .filter { it.isNotEmpty() }
            .joinToString(" ")

    // --- Règles par champ : retournent un message, ou null si la valeur est valide ---

    fun nameIssue(raw: String, requiredMessage: String): String? {
        val name = normalizeName(raw)
        return when {
            name.isEmpty() -> requiredMessage
            name.length > MAX_NAME_LENGTH -> "$MAX_NAME_LENGTH caractères maximum."
            !NAME.matches(name) -> "Utilise uniquement des lettres, espaces, tirets et apostrophes."
            else -> null
        }
    }

    /**
     * @param allowedDomains domaines étudiants acceptés ; liste vide = aucune restriction.
     *   À laisser vide pour la connexion (les comptes existants doivent rester utilisables).
     */
    fun emailIssue(raw: String, allowedDomains: List<String> = emptyList()): String? {
        val email = raw.trim()
        return when {
            email.isEmpty() -> "L'adresse email est obligatoire."
            !isWellFormedEmail(email) -> "Adresse email invalide."
            !isStudentEmail(email, allowedDomains) -> studentDomainMessage(allowedDomains)
            else -> null
        }
    }

    fun passwordIssue(password: String): String? = when {
        password.isEmpty() -> "Le mot de passe est obligatoire."
        password.length < AuthConfig.MIN_PASSWORD_LENGTH ->
            "Le mot de passe doit contenir au moins ${AuthConfig.MIN_PASSWORD_LENGTH} caractères."
        password.length > AuthConfig.MAX_PASSWORD_LENGTH ->
            "Le mot de passe ne doit pas dépasser ${AuthConfig.MAX_PASSWORD_LENGTH} caractères."
        !password.any { it.isLetter() } || !password.any { it.isDigit() } ->
            "Le mot de passe doit contenir au moins une lettre et un chiffre."
        else -> null
    }

    // --- Formulaires complets ---

    /** Connexion : on ne vérifie que la forme de l'email et la présence du mot de passe (pas la politique d'inscription). */
    fun validateLogin(email: String, password: String): FieldErrors = buildMap {
        emailIssue(email)?.let { put(AuthField.EMAIL, it) }
        if (password.isEmpty()) put(AuthField.PASSWORD, "Le mot de passe est obligatoire.")
    }

    fun validateRegistration(
        firstName: String,
        lastName: String,
        email: String,
        password: String,
        confirmPassword: String,
        allowedDomains: List<String> = AuthConfig.studentEmailDomains
    ): FieldErrors = buildMap {
        nameIssue(firstName, "Le prénom est obligatoire.")?.let { put(AuthField.FIRST_NAME, it) }
        nameIssue(lastName, "Le nom est obligatoire.")?.let { put(AuthField.LAST_NAME, it) }
        emailIssue(email, allowedDomains)?.let { put(AuthField.EMAIL, it) }
        passwordIssue(password)?.let { put(AuthField.PASSWORD, it) }
        when {
            confirmPassword.isEmpty() -> put(AuthField.CONFIRM_PASSWORD, "Confirme ton mot de passe.")
            confirmPassword != password ->
                put(AuthField.CONFIRM_PASSWORD, "Les deux mots de passe ne correspondent pas.")
        }
    }

    fun validateResetEmail(email: String): FieldErrors = buildMap {
        emailIssue(email)?.let { put(AuthField.EMAIL, it) }
    }

    // --- Détails ---

    fun isWellFormedEmail(raw: String): Boolean {
        val email = raw.trim()
        if (email.length > MAX_EMAIL_LENGTH || !EMAIL.matches(email)) return false
        val local = email.substringBefore('@')
        return !local.startsWith('.') && !local.endsWith('.') && !email.contains("..")
    }

    /** Vrai si l'email appartient à l'un des domaines autorisés (sous-domaines compris), ou si aucune restriction n'est définie. */
    fun isStudentEmail(email: String, allowedDomains: List<String>): Boolean {
        val domains = cleanDomains(allowedDomains)
        if (domains.isEmpty()) return true
        val host = email.trim().substringAfterLast('@', "").lowercase(Locale.ROOT)
        return domains.any { host == it || host.endsWith(".$it") }
    }

    private fun studentDomainMessage(allowedDomains: List<String>): String {
        val shown = cleanDomains(allowedDomains).joinToString(" ou ") { "…@$it" }
        return "Utilise ton adresse email étudiante ($shown)."
    }

    private fun cleanDomains(domains: List<String>): List<String> =
        domains.map { it.trim().trimStart('@', '.').lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }
}
