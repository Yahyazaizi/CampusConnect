package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.Test;

public class AssistantLogicTest {
    private final AssistantLang fr = AssistantLang.FR;
    private final AssistantLang ar = AssistantLang.AR;

    private static boolean hasArabic(String s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) >= '\u0600' && s.charAt(i) <= '\u06FF') return true;
        return false;
    }

    private static List<String> strings(AssistantStrings s) {
        return Arrays.asList(s.getTitle(), s.getGreeting(), s.getPlaceholder(), s.getDisclaimer(), s.getNewChat(), s.getHistory(),
                s.getNoHistory(), s.getDelete(), s.getClose(), s.getRetry(), s.getThinking(), s.getSources(), s.getContactService(),
                s.getSend(), s.getLangName(), s.getWrite(), s.getCall());
    }

    private static boolean allNotBlank(List<String> l) {
        for (String s : l) if (Texts.isBlank(s)) return false;
        return true;
    }

    private static String rep(String s, int n) {
        return String.join("", Collections.nCopies(n, s));
    }

    /** Équivalent de mapOf(k1 to v1, ...) : paires clé/valeur, ordre conservé, valeurs nulles permises. */
    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    // ---------- Langues et contenu ----------

    @Test
    public void laLangueEstDetecteeSelonLesLettresMajoritaires() {
        assertEquals(ar, AssistantLang.detect("كيف أسجل في الجامعة؟", fr));
        assertEquals(fr, AssistantLang.detect("Comment m'inscrire ?", ar));
        assertEquals(ar, AssistantLang.detect("متى examen ؟ الامتحان", fr));
    }

    @Test
    public void sansLettreOnGardeLaLangueDeRepli() {
        assertEquals(ar, AssistantLang.detect("2026 ?!", ar));
        assertEquals(fr, AssistantLang.detect("", fr));
    }

    @Test
    public void fromCodeReconnaitArSinonFr() {
        assertEquals(ar, AssistantLang.fromCode(" AR "));
        assertEquals(fr, AssistantLang.fromCode("fr"));
        assertEquals(fr, AssistantLang.fromCode(null));
        assertEquals(fr, AssistantLang.fromCode("en"));
    }

    @Test
    public void sixThemesUniquesCouvrentTousLesSujetsDemandes() {
        List<String> topics = new ArrayList<>();
        for (Suggestion s : AssistantContent.suggestions) topics.add(s.getTopic());
        assertEquals(new HashSet<>(Arrays.asList("inscription", "emploi_du_temps", "absences", "examens", "evenements", "administratif")),
                new HashSet<>(topics));
        assertEquals(topics.size(), new HashSet<>(topics).size());
    }

    @Test
    public void chaqueSuggestionExisteEnFrancaisEtEnArabe() {
        for (Suggestion it : AssistantContent.suggestions) {
            assertTrue(it.getTopic(), Texts.isNotBlank(it.getFr()) && !hasArabic(it.getFr()));
            assertTrue(it.getTopic(), hasArabic(it.getAr()));
            assertEquals(it.getFr(), it.text(fr));
            assertEquals(it.getAr(), it.text(ar));
        }
    }

    @Test
    public void lesTextesDInterfaceExistentDansLesDeuxLangues() {
        assertTrue(allNotBlank(strings(AssistantContent.strings(fr))));
        assertTrue(allNotBlank(strings(AssistantContent.strings(ar))));
        assertTrue(hasArabic(AssistantContent.strings(ar).getGreeting()));
        assertFalse(hasArabic(AssistantContent.strings(fr).getGreeting()));
    }

    // ---------- Erreurs réseau et limites ----------

    @Test
    public void unReseauCoupeOuUnDelaiDepasseDonneUnMessageDeConnexionReessayable() {
        for (String it : Arrays.asList("UNAVAILABLE", "DEADLINE_EXCEEDED", "CANCELLED")) {
            AssistantFailure f = AssistantErrors.fromCode(it, null, null, fr);
            assertEquals(it, AssistantErrorKind.NETWORK, f.getKind());
            assertTrue(f.getRetryable());
            assertTrue(f.getMessage().toLowerCase(Locale.ROOT).contains("connexion"));
        }
    }

    @Test
    public void laLimiteDeCadenceDonneUnDelaiDAttenteBorne() {
        assertEquals(2, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "RATE", 2, fr).getRetryAfterSec());
        assertEquals(3, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "RATE", null, fr).getRetryAfterSec());
        assertEquals(60, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "RATE", 999, fr).getRetryAfterSec());
        assertEquals(1, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "RATE", 0, fr).getRetryAfterSec());
        assertEquals(AssistantErrorKind.RATE_LIMIT, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "RATE", 2, fr).getKind());
    }

    @Test
    public void laLimiteQuotidienneNEstPasReessayableEtOrienteVersLeSecretariat() {
        AssistantFailure f = AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "DAILY", null, fr);
        assertEquals(AssistantErrorKind.DAILY_LIMIT, f.getKind());
        assertFalse(f.getRetryable());
        assertTrue(f.getMessage().contains("secrétariat"));
    }

    @Test
    public void laSaturationDuFournisseurEstDistincteDeLaLimiteDeLUtilisateur() {
        assertEquals(AssistantErrorKind.SERVICE_DOWN, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", "PROVIDER", null, fr).getKind());
        assertEquals(AssistantErrorKind.SERVICE_DOWN, AssistantErrors.fromCode("RESOURCE_EXHAUSTED", null, null, fr).getKind());
    }

    @Test
    public void unAssistantNonConfigureOuNonDeployeEstSignaleSansEtreReessayable() {
        for (String it : Arrays.asList("FAILED_PRECONDITION", "NOT_FOUND")) {
            AssistantFailure f = AssistantErrors.fromCode(it, "CONFIG", null, fr);
            assertEquals(AssistantErrorKind.NOT_CONFIGURED, f.getKind());
            assertFalse(f.getRetryable());
        }
    }

    @Test
    public void sessionAbsenteOuRefuseeNEstPasReessayable() {
        for (String it : Arrays.asList("UNAUTHENTICATED", "PERMISSION_DENIED")) {
            AssistantFailure f = AssistantErrors.fromCode(it, null, null, fr);
            assertEquals(AssistantErrorKind.UNAUTHENTICATED, f.getKind());
            assertFalse(f.getRetryable());
        }
    }

    @Test
    public void argumentInvalideCiteLaLimiteEtCodeInconnuDonneUneErreurGenerique() {
        AssistantFailure invalid = AssistantErrors.fromCode("INVALID_ARGUMENT", null, null, fr);
        assertEquals(AssistantErrorKind.INVALID, invalid.getKind());
        assertTrue(invalid.getMessage().contains("" + ChatLogic.MAX_QUESTION));
        assertEquals(AssistantErrorKind.UNKNOWN, AssistantErrors.fromCode("INTERNAL", null, null, fr).getKind());
        assertEquals(AssistantErrorKind.UNKNOWN, AssistantErrors.fromCode(null, null, null, fr).getKind());
        assertTrue(AssistantErrors.unknown(fr).getRetryable());
    }

    @Test
    public void aucunMessageDErreurNeLaisseDeDetailTechniqueEtTousExistentEnArabe() {
        Object[][] cases = {
                {"UNAVAILABLE", null, null}, {"RESOURCE_EXHAUSTED", "RATE", 3}, {"RESOURCE_EXHAUSTED", "DAILY", null},
                {"RESOURCE_EXHAUSTED", "PROVIDER", null}, {"FAILED_PRECONDITION", "CONFIG", null},
                {"UNAUTHENTICATED", null, null}, {"INVALID_ARGUMENT", null, null}, {"INTERNAL", null, null}
        };
        for (Object[] c : cases) {
            String code = (String) c[0];
            String reason = (String) c[1];
            Integer retry = (Integer) c[2];
            String inFr = AssistantErrors.fromCode(code, reason, retry, fr).getMessage();
            String inAr = AssistantErrors.fromCode(code, reason, retry, ar).getMessage();
            assertFalse(code, hasArabic(inFr));
            assertTrue(code, hasArabic(inAr));
            assertFalse(code, inFr.contains("Exception") || inFr.contains("Firebase") || inFr.contains("HTTP"));
        }
    }

    // ---------- Réponses, y compris vides ----------

    @Test
    public void uneReponseNormaleEstLueAvecSesSources() throws Exception {
        AssistantReply r = AssistantParser.parseReply(
                map("status", "ANSWER", "answer", "  Dépose ton dossier avant le 30.  ",
                        "sources", Arrays.asList(map("id", "f1", "question", "Réinscription ?"), map("id", "f2")),
                        "referral", null, "chatId", "c1", "remaining", 29, "lang", "fr"),
                fr);
        assertEquals(ReplyStatus.ANSWER, r.getStatus());
        assertEquals("Dépose ton dossier avant le 30.", r.getText());
        assertEquals(Arrays.asList("Réinscription ?"), r.getSources());
        assertNull(r.getReferral());
        assertEquals("c1", r.getChatId());
        assertEquals(Integer.valueOf(29), r.getRemaining());
    }

    @Test
    public void uneReponseVideDevientUnMessageDeRepliAvecUnServiceJamaisUneBulleVide() throws Exception {
        for (String blank : new String[]{"", "   ", null}) {
            AssistantReply r = AssistantParser.parseReply(map("status", "ANSWER", "answer", blank, "chatId", "c1"), fr);
            assertEquals(ReplyStatus.EMPTY_ANSWER, r.getStatus());
            assertTrue(r.getText().contains("pas pu formuler"));
            assertEquals("Secrétariat / service de la scolarité", r.getReferral().getName());
            assertTrue(r.getSources().isEmpty());
        }
        AssistantReply inArabic = AssistantParser.parseReply(map("answer", "", "lang", "ar"), fr);
        assertEquals(ar, inArabic.getLang());
        assertTrue(hasArabic(inArabic.getText()));
        assertTrue(hasArabic(inArabic.getReferral().getName()));
    }

    @Test
    public void uneReponseSansSourceGardeLeServiceFourniEtIgnoreLesSources() throws Exception {
        AssistantReply r = AssistantParser.parseReply(
                map("status", "NO_SOURCE", "answer", "Information introuvable.",
                        "sources", Arrays.asList(map("question", "x")),
                        "referral", map("name", "Service des examens", "email", "examens@univ.ma", "hours", "9h-16h")),
                fr);
        assertEquals(ReplyStatus.NO_SOURCE, r.getStatus());
        assertEquals(new Referral("Service des examens", "examens@univ.ma", null, "9h-16h", null), r.getReferral());
        assertTrue(r.getSources().isEmpty());
    }

    @Test
    public void unStatutInconnuAvecTexteEstTraiteCommeUneReponse() throws Exception {
        assertEquals(ReplyStatus.ANSWER, AssistantParser.parseReply(map("status", "AUTRE", "answer", "ok"), fr).getStatus());
        assertEquals(ReplyStatus.ANSWER, AssistantParser.parseReply(map("answer", "ok"), fr).getStatus());
    }

    @Test
    public void uneReponseQuiNEstPasUnObjetEstUneErreurReessayable() {
        for (final Object it : new Object[]{null, "texte", 42, Arrays.asList(1)}) {
            AssistantException e = assertThrows(AssistantException.class, () -> AssistantParser.parseReply(it, fr));
            assertEquals(AssistantErrorKind.UNKNOWN, e.getFailure().getKind());
        }
    }

    @Test
    public void remainingAccepteLesNombresDeTousTypes() throws Exception {
        assertEquals(Integer.valueOf(5), AssistantParser.parseReply(map("answer", "a", "remaining", 5L), fr).getRemaining());
        assertEquals(Integer.valueOf(5), AssistantParser.parseReply(map("answer", "a", "remaining", 5.0), fr).getRemaining());
        assertNull(AssistantParser.parseReply(map("answer", "a", "remaining", "x"), fr).getRemaining());
    }

    @Test
    public void leServiceIgnoreLesChampsVidesEtNeFabriqueAucunContact() {
        Referral r = AssistantParser.parseReferral(map("name", " Scolarité ", "email", "  ", "phone", null, "secret", "x"));
        assertEquals(new Referral("Scolarité", null, null, null, null), r);
        assertNull(AssistantParser.parseReferral(map("email", "a@b.ma")));
        assertNull(AssistantParser.parseReferral("texte"));
    }

    // ---------- Conversations ----------

    @Test
    public void lesMessagesStockesSontLusDansLOrdreEtLesEntreesIllisiblesIgnorees() {
        List<Object> raw = Arrays.asList(
                map("role", "user", "text", "Bonjour", "at", 1L),
                "pas une map",
                map("role", "assistant", "text", "Salut", "at", 2.0, "status", "ANSWER"),
                null);
        List<AssistantMessage> m = AssistantParser.parseMessages(raw);
        List<String> texts = new ArrayList<>();
        List<AssistantRole> roles = new ArrayList<>();
        for (AssistantMessage x : m) {
            texts.add(x.getText());
            roles.add(x.getRole());
        }
        assertEquals(Arrays.asList("Bonjour", "Salut"), texts);
        assertEquals(Arrays.asList(AssistantRole.USER, AssistantRole.ASSISTANT), roles);
        assertEquals(2L, m.get(1).getAtMillis());
    }

    @Test
    public void rolesInconnusEtTextesVidesSontEcartes() {
        List<AssistantMessage> m = AssistantParser.parseMessages(Arrays.asList(
                map("role", "system", "text", "x"),
                map("role", "user", "text", "   "),
                map("role", "user"),
                map("role", "user", "text", "ok")));
        assertEquals(1, m.size());
        assertEquals("ok", m.get(0).getText());
    }

    @Test
    public void unMessageAssistantGardeSonStatutSesSourcesEtSonService() {
        List<AssistantMessage> list = AssistantParser.parseMessages(Arrays.asList(
                map("role", "assistant", "text", "Introuvable", "status", "NO_SOURCE",
                        "referral", map("name", "Scolarité", "phone", "0500"),
                        "sources", Arrays.asList(map("question", "Q1")))));
        assertEquals(1, list.size());
        AssistantMessage m = list.get(0);
        assertEquals(ReplyStatus.NO_SOURCE, m.getStatus());
        assertEquals("0500", m.getReferral().getPhone());
        assertEquals(Arrays.asList("Q1"), m.getSources());
    }

    @Test
    public void unChampMessagesAbsentOuInvalideDonneUneListeVide() {
        assertTrue(AssistantParser.parseMessages(null).isEmpty());
        assertTrue(AssistantParser.parseMessages("x").isEmpty());
        assertTrue(AssistantParser.parseMessages(Collections.emptyList()).isEmpty());
    }

    @Test
    public void leTitreCompacteLesEspacesEtTronqueProprement() {
        assertEquals("Comment faire ma réinscription ?", ChatLogic.titleOf("  Comment   faire\nma réinscription ?  "));
        String longTitle = ChatLogic.titleOf(rep("a", 100));
        assertEquals(40, longTitle.length());
        assertTrue(longTitle.endsWith("…"));
        assertEquals("", ChatLogic.titleOf("   "));
    }

    @Test
    public void lEnvoiEstRefusePourUneQuestionVideTropLongueEnCoursOuEnAttente() {
        assertTrue(ChatLogic.canSend("Bonjour", false, 0));
        assertFalse(ChatLogic.canSend("   ", false, 0));
        assertFalse(ChatLogic.canSend(rep("a", ChatLogic.MAX_QUESTION + 1), false, 0));
        assertTrue(ChatLogic.canSend(rep("a", ChatLogic.MAX_QUESTION), false, 0));
        assertFalse(ChatLogic.canSend("Bonjour", true, 0));
        assertFalse(ChatLogic.canSend("Bonjour", false, 2));
    }

    @Test
    public void lesConversationsSontTrieesDeLaPlusRecenteALaPlusAncienne() {
        List<ChatSummary> list = Arrays.asList(new ChatSummary("a", "A", 10, fr), new ChatSummary("b", "B", 30, fr), new ChatSummary("c", "C", 20, ar));
        List<String> ids = new ArrayList<>();
        for (ChatSummary c : ChatLogic.recent(list)) ids.add(c.getId());
        assertEquals(Arrays.asList("b", "c", "a"), ids);
    }

    @Test
    public void leDelaiDAttenteSAfficheDansLesDeuxLangues() {
        assertEquals("Patiente 3 s", ChatLogic.waitLabel(3, fr));
        assertTrue(hasArabic(ChatLogic.waitLabel(3, ar)));
        assertNotNull(ChatLogic.waitLabel(1, ar));
    }

    // ---------- Moteur IA Local (LocalAssistantEngine) ----------

    @Test
    public void leMoteurLocalDetecteCorrectementLeThemeDApresLesMotsCles() {
        assertEquals("inscription", LocalAssistantEngine.detectTopic("Comment faire ma réinscription ?"));
        assertEquals("emploi_du_temps", LocalAssistantEngine.detectTopic("Où trouver mon emploi du temps ?"));
        assertEquals("absences", LocalAssistantEngine.detectTopic("Comment justifier une absence pour maladie ?"));
        assertEquals("examens", LocalAssistantEngine.detectTopic("Quand sont les examens de rattrapage ?"));
        assertEquals("evenements", LocalAssistantEngine.detectTopic("Quels événements et conférences sont prévus ?"));
        assertEquals("administratif", LocalAssistantEngine.detectTopic("Comment contacter l'université ?"));
    }

    @Test
    public void leMoteurLocalGenereDesReponsesValidesEnFrancaisEtEnArabe() {
        for (String topic : Arrays.asList("inscription", "emploi_du_temps", "absences", "examens", "evenements", "administratif")) {
            LocalAnswer frAns = LocalAssistantEngine.generateAnswer("question", fr, topic);
            assertTrue(Texts.isNotBlank(frAns.getText()));
            assertFalse(hasArabic(frAns.getText()));
            assertFalse(frAns.getSources().isEmpty());
            assertNotNull(frAns.getReferral().getName());
            LocalAnswer arAns = LocalAssistantEngine.generateAnswer("سؤال", ar, topic);
            assertTrue(Texts.isNotBlank(arAns.getText()));
            assertTrue(hasArabic(arAns.getText()));
            assertFalse(arAns.getSources().isEmpty());
            assertTrue(hasArabic(arAns.getReferral().getName()));
        }
    }
}
