package com.campusconnect.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantLogicTest {

    private val fr = AssistantLang.FR
    private val ar = AssistantLang.AR
    private fun hasArabic(s: String) = s.any { it in '\u0600'..'\u06FF' }
    private fun strings(s: AssistantStrings) = listOf(
        s.title, s.greeting, s.placeholder, s.disclaimer, s.newChat, s.history, s.noHistory, s.delete, s.close,
        s.retry, s.thinking, s.sources, s.contactService, s.send, s.langName, s.write, s.call
    )

    // ---------- Langues et contenu ----------

    @Test
    fun `la langue est detectee selon les lettres majoritaires`() {
        assertEquals(ar, AssistantLang.detect("كيف أسجل في الجامعة؟", fr))
        assertEquals(fr, AssistantLang.detect("Comment m'inscrire ?", ar))
        assertEquals(ar, AssistantLang.detect("متى examen ؟ الامتحان", fr))
    }

    @Test
    fun `sans lettre on garde la langue de repli`() {
        assertEquals(ar, AssistantLang.detect("2026 ?!", ar))
        assertEquals(fr, AssistantLang.detect("", fr))
    }

    @Test
    fun `fromCode reconnait ar sinon fr`() {
        assertEquals(ar, AssistantLang.fromCode(" AR "))
        assertEquals(fr, AssistantLang.fromCode("fr"))
        assertEquals(fr, AssistantLang.fromCode(null))
        assertEquals(fr, AssistantLang.fromCode("en"))
    }

    @Test
    fun `six themes uniques couvrent tous les sujets demandes`() {
        val topics = AssistantContent.suggestions.map { it.topic }
        assertEquals(
            setOf("inscription", "emploi_du_temps", "absences", "examens", "evenements", "administratif"),
            topics.toSet()
        )
        assertEquals(topics.size, topics.toSet().size)
    }

    @Test
    fun `chaque suggestion existe en francais et en arabe`() {
        AssistantContent.suggestions.forEach {
            assertTrue(it.topic, it.fr.isNotBlank() && !hasArabic(it.fr))
            assertTrue(it.topic, hasArabic(it.ar))
            assertEquals(it.fr, it.text(fr))
            assertEquals(it.ar, it.text(ar))
        }
    }

    @Test
    fun `les textes d'interface existent dans les deux langues`() {
        assertTrue(strings(AssistantContent.strings(fr)).all { it.isNotBlank() })
        assertTrue(strings(AssistantContent.strings(ar)).all { it.isNotBlank() })
        assertTrue(hasArabic(AssistantContent.strings(ar).greeting))
        assertFalse(hasArabic(AssistantContent.strings(fr).greeting))
    }

    // ---------- Erreurs réseau et limites ----------

    @Test
    fun `un reseau coupe ou un delai depasse donne un message de connexion reessayable`() {
        listOf("UNAVAILABLE", "DEADLINE_EXCEEDED", "CANCELLED").forEach {
            val f = AssistantErrors.fromCode(it, null, null, fr)
            assertEquals(it, AssistantErrorKind.NETWORK, f.kind)
            assertTrue(f.retryable)
            assertTrue(f.message.contains("connexion", ignoreCase = true))
        }
    }

    @Test
    fun `la limite de cadence donne un delai d'attente borne`() {
        assertEquals(2, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "RATE", 2, fr).retryAfterSec)
        assertEquals(3, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "RATE", null, fr).retryAfterSec)
        assertEquals(60, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "RATE", 999, fr).retryAfterSec)
        assertEquals(1, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "RATE", 0, fr).retryAfterSec)
        assertEquals(AssistantErrorKind.RATE_LIMIT, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "RATE", 2, fr).kind)
    }

    @Test
    fun `la limite quotidienne n'est pas reessayable et oriente vers le secretariat`() {
        val f = AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "DAILY", null, fr)
        assertEquals(AssistantErrorKind.DAILY_LIMIT, f.kind)
        assertFalse(f.retryable)
        assertTrue(f.message.contains("secrétariat"))
    }

    @Test
    fun `la saturation du fournisseur est distincte de la limite de l'utilisateur`() {
        assertEquals(AssistantErrorKind.SERVICE_DOWN, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "PROVIDER", null, fr).kind)
        assertEquals(AssistantErrorKind.SERVICE_DOWN, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", null, null, fr).kind)
    }

    @Test
    fun `un assistant non configure ou non deploye est signale sans etre reessayable`() {
        listOf("FAILED_PRECONDITION", "NOT_FOUND").forEach {
            val f = AssistantErrors.fromCode(it, "CONFIG", null, fr)
            assertEquals(AssistantErrorKind.NOT_CONFIGURED, f.kind)
            assertFalse(f.retryable)
        }
    }

    @Test
    fun `session absente ou refusee n'est pas reessayable`() {
        listOf("UNAUTHENTICATED", "PERMISSION_DENIED").forEach {
            val f = AssistantErrors.fromCode(it, null, null, fr)
            assertEquals(AssistantErrorKind.UNAUTHENTICATED, f.kind)
            assertFalse(f.retryable)
        }
    }

    @Test
    fun `argument invalide cite la limite et code inconnu donne une erreur generique`() {
        val invalid = AssistantErrors.fromCode("INVALID_ARGUMENT", null, null, fr)
        assertEquals(AssistantErrorKind.INVALID, invalid.kind)
        assertTrue(invalid.message.contains("${ChatLogic.MAX_QUESTION}"))
        assertEquals(AssistantErrorKind.UNKNOWN, AssistantErrors.fromCode("INTERNAL", null, null, fr).kind)
        assertEquals(AssistantErrorKind.UNKNOWN, AssistantErrors.fromCode(null, null, null, fr).kind)
        assertTrue(AssistantErrors.unknown(fr).retryable)
    }

    @Test
    fun `aucun message d'erreur ne laisse de detail technique et tous existent en arabe`() {
        val cases = listOf(
            Triple("UNAVAILABLE", null, null), Triple("RESOURCE_EXHAUSTED", "RATE", 3), Triple("RESOURCE_EXHAUSTED", "DAILY", null),
            Triple("RESOURCE_EXHAUSTED", "PROVIDER", null), Triple("FAILED_PRECONDITION", "CONFIG", null),
            Triple("UNAUTHENTICATED", null, null), Triple("INVALID_ARGUMENT", null, null), Triple("INTERNAL", null, null)
        )
        cases.forEach { (code, reason, retry) ->
            val inFr = AssistantErrors.fromCode(code, reason, retry, fr).message
            val inAr = AssistantErrors.fromCode(code, reason, retry, ar).message
            assertFalse(code, hasArabic(inFr))
            assertTrue(code, hasArabic(inAr))
            assertFalse(code, inFr.contains("Exception") || inFr.contains("Firebase") || inFr.contains("HTTP"))
        }
    }

    // ---------- Réponses, y compris vides ----------

    private fun reply(vararg pairs: Pair<String, Any?>) = mapOf(*pairs)

    @Test
    fun `une reponse normale est lue avec ses sources`() {
        val r = AssistantParser.parseReply(
            reply(
                "status" to "ANSWER", "answer" to "  Dépose ton dossier avant le 30.  ",
                "sources" to listOf(mapOf("id" to "f1", "question" to "Réinscription ?"), mapOf("id" to "f2")),
                "referral" to null, "chatId" to "c1", "remaining" to 29, "lang" to "fr"
            ),
            fr
        )
        assertEquals(ReplyStatus.ANSWER, r.status)
        assertEquals("Dépose ton dossier avant le 30.", r.text)
        assertEquals(listOf("Réinscription ?"), r.sources)
        assertNull(r.referral)
        assertEquals("c1", r.chatId)
        assertEquals(29, r.remaining)
    }

    @Test
    fun `une reponse vide devient un message de repli avec un service, jamais une bulle vide`() {
        listOf("", "   ", null).forEach { blank ->
            val r = AssistantParser.parseReply(reply("status" to "ANSWER", "answer" to blank, "chatId" to "c1"), fr)
            assertEquals(ReplyStatus.EMPTY_ANSWER, r.status)
            assertTrue(r.text.contains("pas pu formuler"))
            assertEquals("Secrétariat / service de la scolarité", r.referral?.name)
            assertTrue(r.sources.isEmpty())
        }
        val inArabic = AssistantParser.parseReply(reply("answer" to "", "lang" to "ar"), fr)
        assertEquals(ar, inArabic.lang)
        assertTrue(hasArabic(inArabic.text))
        assertTrue(hasArabic(inArabic.referral!!.name))
    }

    @Test
    fun `une reponse sans source garde le service fourni et ignore les sources`() {
        val r = AssistantParser.parseReply(
            reply(
                "status" to "NO_SOURCE", "answer" to "Information introuvable.",
                "sources" to listOf(mapOf("question" to "x")),
                "referral" to mapOf("name" to "Service des examens", "email" to "examens@univ.ma", "hours" to "9h-16h")
            ),
            fr
        )
        assertEquals(ReplyStatus.NO_SOURCE, r.status)
        assertEquals(Referral("Service des examens", email = "examens@univ.ma", hours = "9h-16h"), r.referral)
        assertTrue(r.sources.isEmpty())
    }

    @Test
    fun `un statut inconnu avec texte est traite comme une reponse`() {
        assertEquals(ReplyStatus.ANSWER, AssistantParser.parseReply(reply("status" to "AUTRE", "answer" to "ok"), fr).status)
        assertEquals(ReplyStatus.ANSWER, AssistantParser.parseReply(reply("answer" to "ok"), fr).status)
    }

    @Test
    fun `une reponse qui n'est pas un objet est une erreur reessayable`() {
        listOf<Any?>(null, "texte", 42, listOf(1)).forEach {
            val e = assertThrows(AssistantException::class.java) { AssistantParser.parseReply(it, fr) }
            assertEquals(AssistantErrorKind.UNKNOWN, e.failure.kind)
        }
    }

    @Test
    fun `remaining accepte les nombres de tous types`() {
        assertEquals(5, AssistantParser.parseReply(reply("answer" to "a", "remaining" to 5L), fr).remaining)
        assertEquals(5, AssistantParser.parseReply(reply("answer" to "a", "remaining" to 5.0), fr).remaining)
        assertNull(AssistantParser.parseReply(reply("answer" to "a", "remaining" to "x"), fr).remaining)
    }

    @Test
    fun `le service ignore les champs vides et ne fabrique aucun contact`() {
        val r = AssistantParser.parseReferral(mapOf("name" to " Scolarité ", "email" to "  ", "phone" to null, "secret" to "x"))
        assertEquals(Referral("Scolarité"), r)
        assertNull(AssistantParser.parseReferral(mapOf("email" to "a@b.ma")))
        assertNull(AssistantParser.parseReferral("texte"))
    }

    // ---------- Conversations ----------

    @Test
    fun `les messages stockes sont lus dans l'ordre et les entrees illisibles ignorees`() {
        val raw = listOf(
            mapOf("role" to "user", "text" to "Bonjour", "at" to 1L),
            "pas une map",
            mapOf("role" to "assistant", "text" to "Salut", "at" to 2.0, "status" to "ANSWER"),
            null
        )
        val m = AssistantParser.parseMessages(raw)
        assertEquals(listOf("Bonjour", "Salut"), m.map { it.text })
        assertEquals(listOf(AssistantRole.USER, AssistantRole.ASSISTANT), m.map { it.role })
        assertEquals(2L, m[1].atMillis)
    }

    @Test
    fun `roles inconnus et textes vides sont ecartes`() {
        val m = AssistantParser.parseMessages(
            listOf(
                mapOf("role" to "system", "text" to "x"),
                mapOf("role" to "user", "text" to "   "),
                mapOf("role" to "user"),
                mapOf("role" to "user", "text" to "ok")
            )
        )
        assertEquals(listOf("ok"), m.map { it.text })
    }

    @Test
    fun `un message assistant garde son statut, ses sources et son service`() {
        val m = AssistantParser.parseMessages(
            listOf(
                mapOf(
                    "role" to "assistant", "text" to "Introuvable", "status" to "NO_SOURCE",
                    "referral" to mapOf("name" to "Scolarité", "phone" to "0500"),
                    "sources" to listOf(mapOf("question" to "Q1"))
                )
            )
        ).single()
        assertEquals(ReplyStatus.NO_SOURCE, m.status)
        assertEquals("0500", m.referral?.phone)
        assertEquals(listOf("Q1"), m.sources)
    }

    @Test
    fun `un champ messages absent ou invalide donne une liste vide`() {
        assertTrue(AssistantParser.parseMessages(null).isEmpty())
        assertTrue(AssistantParser.parseMessages("x").isEmpty())
        assertTrue(AssistantParser.parseMessages(emptyList<Any>()).isEmpty())
    }

    @Test
    fun `le titre compacte les espaces et tronque proprement`() {
        assertEquals("Comment faire ma réinscription ?", ChatLogic.titleOf("  Comment   faire\nma réinscription ?  "))
        val long = ChatLogic.titleOf("a".repeat(100))
        assertEquals(40, long.length)
        assertTrue(long.endsWith("…"))
        assertEquals("", ChatLogic.titleOf("   "))
    }

    @Test
    fun `l'envoi est refuse pour une question vide, trop longue, en cours ou en attente`() {
        assertTrue(ChatLogic.canSend("Bonjour", busy = false, cooldownSec = 0))
        assertFalse(ChatLogic.canSend("   ", busy = false, cooldownSec = 0))
        assertFalse(ChatLogic.canSend("a".repeat(ChatLogic.MAX_QUESTION + 1), busy = false, cooldownSec = 0))
        assertTrue(ChatLogic.canSend("a".repeat(ChatLogic.MAX_QUESTION), busy = false, cooldownSec = 0))
        assertFalse(ChatLogic.canSend("Bonjour", busy = true, cooldownSec = 0))
        assertFalse(ChatLogic.canSend("Bonjour", busy = false, cooldownSec = 2))
    }

    @Test
    fun `les conversations sont triees de la plus recente a la plus ancienne`() {
        val list = listOf(ChatSummary("a", "A", 10, fr), ChatSummary("b", "B", 30, fr), ChatSummary("c", "C", 20, ar))
        assertEquals(listOf("b", "c", "a"), ChatLogic.recent(list).map { it.id })
    }

    @Test
    fun `le delai d'attente s'affiche dans les deux langues`() {
        assertEquals("Patiente 3 s", ChatLogic.waitLabel(3, fr))
        assertTrue(hasArabic(ChatLogic.waitLabel(3, ar)))
        assertNotNull(ChatLogic.waitLabel(1, ar))
    }

    // ---------- Moteur IA Local (LocalAssistantEngine) ----------

    @Test
    fun `le moteur local detecte correctement le theme d'apres les mots-cles`() {
        assertEquals("inscription", LocalAssistantEngine.detectTopic("Comment faire ma réinscription ?"))
        assertEquals("emploi_du_temps", LocalAssistantEngine.detectTopic("Où trouver mon emploi du temps ?"))
        assertEquals("absences", LocalAssistantEngine.detectTopic("Comment justifier une absence pour maladie ?"))
        assertEquals("examens", LocalAssistantEngine.detectTopic("Quand sont les examens de rattrapage ?"))
        assertEquals("evenements", LocalAssistantEngine.detectTopic("Quels événements et conférences sont prévus ?"))
        assertEquals("administratif", LocalAssistantEngine.detectTopic("Comment contacter l'université ?"))
    }

    @Test
    fun `le moteur local genere des reponses valides en francais et en arabe`() {
        val topics = listOf("inscription", "emploi_du_temps", "absences", "examens", "evenements", "administratif")
        topics.forEach { topic ->
            val frAns = LocalAssistantEngine.generateAnswer("question", fr, topic)
            assertTrue(frAns.text.isNotBlank())
            assertFalse(hasArabic(frAns.text))
            assertTrue(frAns.sources.isNotEmpty())
            assertNotNull(frAns.referral?.name)

            val arAns = LocalAssistantEngine.generateAnswer("سؤال", ar, topic)
            assertTrue(arAns.text.isNotBlank())
            assertTrue(hasArabic(arAns.text))
            assertTrue(arAns.sources.isNotEmpty())
            assertTrue(hasArabic(arAns.referral!!.name))
        }
    }
}
