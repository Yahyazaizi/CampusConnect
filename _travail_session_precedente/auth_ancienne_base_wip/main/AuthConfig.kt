package com.campusconnect.app.data

/**
 * Réglages de l'authentification, regroupés ici pour être modifiés à un seul endroit.
 * Aucune dépendance à Android ni à Firebase.
 */
object AuthConfig {

    /**
     * Domaines d'email étudiant acceptés à l'INSCRIPTION, par exemple `listOf("uca.ac.ma")`.
     * Les sous-domaines sont acceptés (`etu.uca.ac.ma` passe si `uca.ac.ma` est listé).
     *
     * Liste vide = tout email valide est accepté. À renseigner avec le domaine réel de ton université.
     * La CONNEXION n'est jamais restreinte : les comptes déjà créés continuent de fonctionner.
     *
     * Attention : cette restriction n'est qu'un confort d'interface (n'importe qui peut appeler
     * l'API Firebase directement). Pour une garantie côté serveur, voir etapes/ETAPE_05_authentification.md.
     */
    val studentEmailDomains: List<String> = emptyList()

    /**
     * true  : l'accès à l'application exige un email vérifié (écran de vérification bloquant).
     * false : la vérification est proposée après l'inscription mais reste facultative.
     *
     * Valeur par défaut `false` pour ne pas verrouiller les comptes déjà créés (leur email n'a jamais
     * été vérifié). Passe à `true` quand tu es prêt à exiger la vérification pour tout le monde.
     */
    val requireVerifiedEmail: Boolean = false

    /** Politique de mot de passe appliquée à l'inscription (Firebase impose lui-même 6 caractères minimum). */
    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_PASSWORD_LENGTH = 128
}
