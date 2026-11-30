package com.campusconnect.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidatorTest {

    private val noDomainRestriction = emptyList<String>()

    // ---------- Email ----------

    @Test
    fun `des emails bien formes sont acceptes`() {
        listOf(
            "prenom.nom@universite.ma",
            "a+tag@sub.domaine.fr",
            "  etudiant@univ.ac.ma  ",
            "Prenom.Nom@Univ.MA"
        ).forEach { assertNull(it, AuthValidator.emailIssue(it)) }
    }

    @Test
    fun `des emails mal formes sont refuses`() {
        listOf(
            "pas-un-email", "a@b", "a@b.c", "a b@c.com", "@x.com", "a@@x.com",
            "a@x..com", ".a@x.com", "a.@x.com", "a..b@x.com", "a@x.com.", "a@.com"
        ).forEach { assertEquals(it, "Adresse email invalide.", AuthValidator.emailIssue(it)) }
    }

    @Test
    fun `un email vide ou blanc est signale comme obligatoire`() {
        assertEquals("L'adresse email est obligatoire.", AuthValidator.emailIssue(""))
        assertEquals("L'adresse email est obligatoire.", AuthValidator.emailIssue("   "))
    }

    @Test
    fun `un email trop long est refuse`() {
        val tooLong = "a".repeat(250) + "@x.com"
        assertNotNull(AuthValidator.emailIssue(tooLong))
    }

    @Test
    fun `normalizeEmail retire les espaces et passe en minuscules`() {
        assertEquals("prenom.nom@univ.ma", AuthValidator.normalizeEmail("  Prenom.NOM@Univ.MA \n"))
    }

    // ---------- Email étudiant (domaines autorisés) ----------

    @Test
    fun `sans domaine configure tout email valide est accepte`() {
        assertTrue(AuthValidator.isStudentEmail("quelquun@gmail.com", noDomainRestriction))
        assertNull(AuthValidator.emailIssue("quelquun@gmail.com", noDomainRestriction))
    }

    @Test
    fun `le domaine exact et ses sous-domaines sont acceptes`() {
        val domains = listOf("uca.ac.ma")
        assertTrue(AuthValidator.isStudentEmail("a@uca.ac.ma", domains))
        assertTrue(AuthValidator.isStudentEmail("a@etu.uca.ac.ma", domains))
        assertTrue(AuthValidator.isStudentEmail("A@UCA.AC.MA", domains))
    }

    @Test
    fun `un domaine qui ressemble au domaine etudiant est refuse`() {
        val domains = listOf("uca.ac.ma")
        assertFalse(AuthValidator.isStudentEmail("a@gmail.com", domains))
        assertFalse(AuthValidator.isStudentEmail("a@evil-uca.ac.ma", domains))
        assertFalse(AuthValidator.isStudentEmail("a@uca.ac.ma.evil.com", domains))
        assertFalse(AuthValidator.isStudentEmail("uca.ac.ma@gmail.com", domains))
    }

    @Test
    fun `les domaines configures sont nettoyes`() {
        val domains = listOf("@Uca.AC.ma", " .univ.ma ", "")
        assertTrue(AuthValidator.isStudentEmail("a@uca.ac.ma", domains))
        assertTrue(AuthValidator.isStudentEmail("a@univ.ma", domains))
        assertFalse(AuthValidator.isStudentEmail("a@autre.ma", domains))
    }

    @Test
    fun `une liste de domaines vides ou blancs n'impose aucune restriction`() {
        assertTrue(AuthValidator.isStudentEmail("a@gmail.com", listOf("", "  ", "@")))
    }

    @Test
    fun `le message de domaine etudiant cite les domaines attendus`() {
        val message = AuthValidator.emailIssue("a@gmail.com", listOf("uca.ac.ma", "univ.ma"))
        assertEquals("Utilise ton adresse email étudiante (…@uca.ac.ma ou …@univ.ma).", message)
    }

    // ---------- Noms ----------

    @Test
    fun `des noms et prenoms courants sont acceptes`() {
        listOf("Jean-Pierre", "O'Brien", "N’Diaye", "Marie Curie", "Élodie", "Zoë", "محمد", "El Idrissi")
            .forEach { assertNull(it, AuthValidator.nameIssue(it, "obligatoire")) }
    }

    @Test
    fun `un nom vide ou blanc renvoie le message obligatoire fourni`() {
        assertEquals("Le prénom est obligatoire.", AuthValidator.nameIssue("", "Le prénom est obligatoire."))
        assertEquals("Le nom est obligatoire.", AuthValidator.nameIssue("   ", "Le nom est obligatoire."))
    }

    @Test
    fun `un nom avec chiffres ou symboles est refuse`() {
        listOf("Jean2", "Jean_", "@dmin", "<script>", "-Jean", "12345").forEach {
            assertEquals(
                it,
                "Utilise uniquement des lettres, espaces, tirets et apostrophes.",
                AuthValidator.nameIssue(it, "obligatoire")
            )
        }
    }

    @Test
    fun `un nom trop long est refuse`() {
        assertNotNull(AuthValidator.nameIssue("a".repeat(AuthValidator.MAX_NAME_LENGTH + 1), "obligatoire"))
        assertNull(AuthValidator.nameIssue("a".repeat(AuthValidator.MAX_NAME_LENGTH), "obligatoire"))
    }

    @Test
    fun `normalizeName et fullName suppriment les espaces en trop`() {
        assertEquals("Jean Pierre", AuthValidator.normalizeName("  Jean    Pierre \t"))
        assertEquals("Amina Benali", AuthValidator.fullName("  Amina ", " Benali  "))
        assertEquals("Benali", AuthValidator.fullName("", "Benali"))
    }

    // ---------- Mot de passe ----------

    @Test
    fun `un mot de passe valide est accepte`() {
        listOf("abcd1234", "Mot de passe 1", "éèàùçé1234", "A1" + "b".repeat(6))
            .forEach { assertNull(it, AuthValidator.passwordIssue(it)) }
    }

    @Test
    fun `un mot de passe vide est signale comme obligatoire`() {
        assertEquals("Le mot de passe est obligatoire.", AuthValidator.passwordIssue(""))
    }

    @Test
    fun `un mot de passe trop court est refuse`() {
        assertEquals(
            "Le mot de passe doit contenir au moins 8 caractères.",
            AuthValidator.passwordIssue("abc123")
        )
    }

    @Test
    fun `un mot de passe sans chiffre ou sans lettre est refuse`() {
        val expected = "Le mot de passe doit contenir au moins une lettre et un chiffre."
        assertEquals(expected, AuthValidator.passwordIssue("abcdefghij"))
        assertEquals(expected, AuthValidator.passwordIssue("1234567890"))
    }

    @Test
    fun `un mot de passe trop long est refuse`() {
        val tooLong = "a1" + "b".repeat(AuthConfig.MAX_PASSWORD_LENGTH)
        assertNotNull(AuthValidator.passwordIssue(tooLong))
    }

    // ---------- Connexion ----------

    @Test
    fun `connexion valide sans erreur`() {
        assertTrue(AuthValidator.validateLogin("a@univ.ma", "x").isEmpty())
    }

    @Test
    fun `la connexion n'impose pas la politique de mot de passe de l'inscription`() {
        // Les comptes existants ont pu être créés avec 6 caractères (minimum Firebase) : ils doivent pouvoir se connecter
        assertTrue(AuthValidator.validateLogin("a@univ.ma", "abc123").isEmpty())
        assertTrue(AuthValidator.validateLogin("a@univ.ma", "motdepassesanschiffre").isEmpty())
    }

    @Test
    fun `la connexion n'impose pas de domaine etudiant`() {
        assertTrue(AuthValidator.validateLogin("ancien.compte@gmail.com", "x").isEmpty())
    }

    @Test
    fun `connexion avec champs vides signale email et mot de passe`() {
        val errors = AuthValidator.validateLogin("", "")
        assertEquals(setOf(AuthField.EMAIL, AuthField.PASSWORD), errors.keys)
    }

    @Test
    fun `connexion avec email mal forme signale l'email seulement`() {
        val errors = AuthValidator.validateLogin("pas-un-email", "secret")
        assertEquals(setOf(AuthField.EMAIL), errors.keys)
    }

    // ---------- Inscription ----------

    private fun register(
        first: String = "Amina",
        last: String = "Benali",
        email: String = "amina.benali@univ.ma",
        password: String = "motdepasse1",
        confirm: String = password,
        domains: List<String> = noDomainRestriction
    ) = AuthValidator.validateRegistration(first, last, email, password, confirm, domains)

    @Test
    fun `inscription valide sans erreur`() {
        assertTrue(register().isEmpty())
    }

    @Test
    fun `inscription avec tous les champs vides signale chaque champ`() {
        val errors = register(first = "", last = "", email = "", password = "", confirm = "")
        assertEquals(
            setOf(
                AuthField.FIRST_NAME, AuthField.LAST_NAME, AuthField.EMAIL,
                AuthField.PASSWORD, AuthField.CONFIRM_PASSWORD
            ),
            errors.keys
        )
        assertEquals("Le prénom est obligatoire.", errors[AuthField.FIRST_NAME])
        assertEquals("Le nom est obligatoire.", errors[AuthField.LAST_NAME])
        assertEquals("Confirme ton mot de passe.", errors[AuthField.CONFIRM_PASSWORD])
    }

    @Test
    fun `inscription avec confirmation differente est refusee`() {
        val errors = register(password = "motdepasse1", confirm = "motdepasse2")
        assertEquals(setOf(AuthField.CONFIRM_PASSWORD), errors.keys)
        assertEquals("Les deux mots de passe ne correspondent pas.", errors[AuthField.CONFIRM_PASSWORD])
    }

    @Test
    fun `inscription avec mot de passe faible signale seulement le mot de passe`() {
        val errors = register(password = "abc", confirm = "abc")
        assertEquals(setOf(AuthField.PASSWORD), errors.keys)
    }

    @Test
    fun `inscription avec email hors domaine etudiant est refusee`() {
        val errors = register(email = "amina@gmail.com", domains = listOf("univ.ma"))
        assertEquals(setOf(AuthField.EMAIL), errors.keys)
        assertTrue(errors.getValue(AuthField.EMAIL).contains("univ.ma"))
    }

    @Test
    fun `inscription avec email du domaine etudiant est acceptee`() {
        assertTrue(register(email = "amina@etu.univ.ma", domains = listOf("univ.ma")).isEmpty())
    }

    // ---------- Réinitialisation ----------

    @Test
    fun `reinitialisation valide et invalide`() {
        assertTrue(AuthValidator.validateResetEmail("a@univ.ma").isEmpty())
        assertEquals(setOf(AuthField.EMAIL), AuthValidator.validateResetEmail("").keys)
        assertEquals(setOf(AuthField.EMAIL), AuthValidator.validateResetEmail("abc").keys)
    }
}
