package com.campusconnect.app.data

/** Champ -> message d'erreur en français. Map vide = formulaire valide. */
typealias FieldErrors = Map<String, String>

object Fields {
    const val NOM = "nom"
    const val PRENOM = "prenom"
    const val EMAIL = "email"
    const val PASSWORD = "password"
    const val CONFIRM = "confirm"
    const val FILIERE = "filiere"
    const val ANNEE = "annee"
    const val GROUPE = "groupe"
}

object AuthValidator {
    /**
     * Domaines acceptés pour l'email étudiant à l'INSCRIPTION (ex. listOf("emsi-edu.ma")).
     * Liste vide = toute adresse valide est acceptée. Jamais appliqué à la connexion
     * (les comptes existants doivent pouvoir se connecter).
     */
    val allowedEmailDomains: List<String> = emptyList()

    private val EMAIL = Regex("^[A-Za-z0-9._%+'-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$")
    private val NAME = Regex("^\\p{L}[\\p{L} '’.-]*$")

    fun validateEmail(
        email: String,
        domains: List<String> = emptyList()
    ): String? {
        val e = email.trim()
        if (e.isEmpty()) return "L'email est obligatoire."
        if (!EMAIL.matches(e)) return "Adresse email invalide."
        if (domains.isNotEmpty()) {
            val domain = e.substringAfter('@').lowercase()
            if (domains.none { domain == it.lowercase() || domain.endsWith("." + it.lowercase()) }) {
                return "Utilise ton email étudiant (@${domains.first()})."
            }
        }
        return null
    }

    fun validateName(value: String, label: String): String? {
        val v = value.trim()
        if (v.isEmpty()) return "$label obligatoire."
        if (v.length < 2) return "$label trop court (2 caractères minimum)."
        if (v.length > 60) return "$label trop long (60 caractères maximum)."
        if (!NAME.matches(v)) return "$label : lettres, espaces, apostrophes et tirets uniquement."
        return null
    }

    fun validateNewPassword(password: String): String? = when {
        password.isEmpty() -> "Le mot de passe est obligatoire."
        password.length < 8 -> "8 caractères minimum."
        password.length > 128 -> "128 caractères maximum."
        password.none { it.isLetter() } -> "Ajoute au moins une lettre."
        password.none { it.isDigit() } -> "Ajoute au moins un chiffre."
        else -> null
    }

    fun validateLogin(email: String, password: String): FieldErrors = buildMap {
        validateEmail(email)?.let { put(Fields.EMAIL, it) }
        if (password.isEmpty()) put(Fields.PASSWORD, "Le mot de passe est obligatoire.")
    }

    fun validateRegister(
        nom: String, prenom: String, email: String,
        password: String, confirm: String, filiere: String,
        domains: List<String> = allowedEmailDomains
    ): FieldErrors = buildMap {
        validateName(nom, "Nom")?.let { put(Fields.NOM, it) }
        validateName(prenom, "Prénom")?.let { put(Fields.PRENOM, it) }
        validateEmail(email, domains)?.let { put(Fields.EMAIL, it) }
        validateNewPassword(password)?.let { put(Fields.PASSWORD, it) }
        if (!containsKey(Fields.PASSWORD) && confirm != password) {
            put(Fields.CONFIRM, "Les mots de passe ne correspondent pas.")
        }
        if (filiere.trim().length > 40) put(Fields.FILIERE, "40 caractères maximum.")
    }

    fun validateReset(email: String): FieldErrors = buildMap {
        validateEmail(email)?.let { put(Fields.EMAIL, it) }
    }
}

object ProfileValidator {
    private val GROUP = Regex("^[\\p{L}\\p{N} _-]+$")

    /** Année d'étude : vide = non renseignée (0), sinon entier de 1 à 7. */
    fun parseAnnee(raw: String): Int? {
        val t = raw.trim()
        if (t.isEmpty()) return 0
        val n = t.toIntOrNull() ?: return null
        return if (n in 1..7) n else null
    }

    fun validate(
        nom: String, prenom: String, filiere: String, anneeEtude: String, groupe: String
    ): FieldErrors = buildMap {
        AuthValidator.validateName(nom, "Nom")?.let { put(Fields.NOM, it) }
        AuthValidator.validateName(prenom, "Prénom")?.let { put(Fields.PRENOM, it) }
        if (filiere.trim().length > 40) put(Fields.FILIERE, "40 caractères maximum.")
        if (parseAnnee(anneeEtude) == null) put(Fields.ANNEE, "Entre 1 et 7 (ou laisse vide).")
        val g = groupe.trim()
        if (g.length > 20) put(Fields.GROUPE, "20 caractères maximum.")
        else if (g.isNotEmpty() && !GROUP.matches(g)) put(Fields.GROUPE, "Lettres, chiffres, espaces, _ et - uniquement.")
    }
}
