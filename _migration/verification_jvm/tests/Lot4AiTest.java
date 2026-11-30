package com.campusconnect.app.data;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;
import com.google.firebase.functions.FirebaseFunctionsException.Code;
import com.google.firebase.functions.HttpsCallableReference;
import com.google.firebase.functions.HttpsCallableResult;
import java.lang.reflect.Proxy;
import java.util.*;

/** Vérifie AiRepository contre un « serveur » simulé : paramètres envoyés, lecture de la réponse, TOUTES les erreurs. Aucune IA locale. */
public class Lot4AiTest {
    static int ok = 0, ko = 0;
    static void check(String name, boolean cond) { if (cond) { ok++; System.out.println("OK   " + name); } else { ko++; System.out.println("ECHEC " + name); } }

    static Object lastData; static int calls = 0;
    static void serverReturns(Object data) {
        FirebaseFunctions.FAKE = new HttpsCallableReference() {
            @Override public Task<HttpsCallableResult> call(Object d) { calls++; lastData = d; return Tasks.forResult(new HttpsCallableResult(data)); }
        };
    }
    static void serverFails(Exception e) {
        FirebaseFunctions.FAKE = new HttpsCallableReference() {
            @Override public Task<HttpsCallableResult> call(Object d) { calls++; lastData = d; return Tasks.forException(e); }
        };
    }
    static AiRepository repo(boolean signedIn) {
        FirebaseAuth auth = new FirebaseAuth() {
            @Override public FirebaseUser getCurrentUser() {
                if (!signedIn) return null;
                return (FirebaseUser) Proxy.newProxyInstance(Lot4AiTest.class.getClassLoader(), new Class<?>[] {FirebaseUser.class},
                        (p, m, a) -> m.getName().equals("getUid") ? "uid1" : null);
            }
        };
        return new AiRepository(null, auth);
    }
    static Map<String, Object> det(String reason, Integer retry) { Map<String, Object> m = new HashMap<>(); m.put("reason", reason); if (retry != null) m.put("retryAfterSec", retry); return m; }
    static Throwable error(Task<AssistantReply> t) { return t.isSuccessful() ? null : t.getException(); }
    static AssistantFailure failure(Task<AssistantReply> t) { Throwable e = error(t); return e instanceof AssistantException ? ((AssistantException) e).getFailure() : null; }

    public static void main(String[] a) throws Exception {
        // 1. appel nominal : nom de la fonction, paramètres, lecture de la réponse du serveur
        Map<String, Object> srv = new HashMap<>();
        srv.put("status", "ANSWER"); srv.put("answer", "Dépose ton dossier au secrétariat."); srv.put("chatId", "abc123"); srv.put("remaining", 27); srv.put("lang", "fr");
        srv.put("sources", Arrays.asList(Collections.singletonMap("question", "Comment me réinscrire ?")));
        serverReturns(srv);
        Task<AssistantReply> t = repo(true).askTask("  Comment me réinscrire ?  ", AssistantLang.FR, "chat_old", "inscription");
        check("fonction appelée = askAssistant", "askAssistant".equals(FirebaseFunctions.lastName));
        @SuppressWarnings("unchecked") Map<String, Object> sent = (Map<String, Object>) lastData;
        check("question envoyée nettoyée", "Comment me réinscrire ?".equals(sent.get("question")));
        check("langue / chatId / thème transmis", "fr".equals(sent.get("lang")) && "chat_old".equals(sent.get("chatId")) && "inscription".equals(sent.get("topic")));
        check("aucune clé ni secret dans la requête", sent.keySet().stream().noneMatch(k -> k.toLowerCase().contains("key") || k.toLowerCase().contains("token")));
        check("réponse du SERVEUR affichée telle quelle", t.isSuccessful() && "Dépose ton dossier au secrétariat.".equals(t.getResult().getText()));
        check("chatId du serveur repris", "abc123".equals(t.getResult().getChatId()));
        check("quota restant = valeur serveur (27, pas 999)", Integer.valueOf(27).equals(t.getResult().getRemaining()));
        check("sources lues", t.getResult().getSources().equals(Arrays.asList("Comment me réinscrire ?")) && t.getResult().getStatus() == ReplyStatus.ANSWER);

        // 2. champs optionnels absents
        calls = 0; serverReturns(srv);
        repo(true).askTask("Bonjour", AssistantLang.FR, null);
        @SuppressWarnings("unchecked") Map<String, Object> s2 = (Map<String, Object>) lastData;
        check("sans chatId ni thème : champs absents", !s2.containsKey("chatId") && !s2.containsKey("topic"));

        // 3. réponse vide / NO_SOURCE / mal formée
        Map<String, Object> empty = new HashMap<>(); empty.put("status", "ANSWER"); empty.put("answer", "   "); empty.put("chatId", "c");
        serverReturns(empty); t = repo(true).askTask("q", AssistantLang.FR, null);
        check("réponse vide → EMPTY_ANSWER + service orienté", t.isSuccessful() && t.getResult().getStatus() == ReplyStatus.EMPTY_ANSWER && t.getResult().getReferral() != null && !t.getResult().getText().isBlank());
        Map<String, Object> ns = new HashMap<>(); ns.put("status", "NO_SOURCE"); ns.put("answer", "Pas trouvé"); ns.put("chatId", "c"); ns.put("referral", Collections.singletonMap("name", "Scolarité"));
        serverReturns(ns); t = repo(true).askTask("q", AssistantLang.FR, null);
        check("NO_SOURCE : service du serveur conservé, aucune source", t.isSuccessful() && t.getResult().getStatus() == ReplyStatus.NO_SOURCE && "Scolarité".equals(t.getResult().getReferral().getName()) && t.getResult().getSources().isEmpty());
        serverReturns("n'importe quoi"); t = repo(true).askTask("q", AssistantLang.FR, null);
        check("réponse non conforme → erreur UNKNOWN (pas de texte inventé)", failure(t) != null && failure(t).getKind() == AssistantErrorKind.UNKNOWN);
        serverReturns(null); t = repo(true).askTask("q", AssistantLang.FR, null);
        check("réponse null → erreur UNKNOWN", failure(t) != null && failure(t).getKind() == AssistantErrorKind.UNKNOWN);

        // 4. erreurs du serveur
        serverFails(new FirebaseFunctionsException("x", Code.RESOURCE_EXHAUSTED, det("RATE", 2)));
        AssistantFailure f = failure(repo(true).askTask("q", AssistantLang.FR, null));
        check("RATE : RATE_LIMIT, attente 2 s, réessayable", f != null && f.getKind() == AssistantErrorKind.RATE_LIMIT && f.getRetryAfterSec() == 2 && f.getRetryable());
        serverFails(new FirebaseFunctionsException("x", Code.RESOURCE_EXHAUSTED, det("DAILY", null)));
        f = failure(repo(true).askTask("q", AssistantLang.FR, null));
        check("DAILY : DAILY_LIMIT non réessayable", f != null && f.getKind() == AssistantErrorKind.DAILY_LIMIT && !f.getRetryable());
        serverFails(new FirebaseFunctionsException("x", Code.RESOURCE_EXHAUSTED, det("PROVIDER", null)));
        f = failure(repo(true).askTask("q", AssistantLang.FR, null));
        check("PROVIDER saturé : SERVICE_DOWN réessayable", f != null && f.getKind() == AssistantErrorKind.SERVICE_DOWN && f.getRetryable());
        serverFails(new FirebaseFunctionsException("x", Code.FAILED_PRECONDITION, det("CONFIG", null)));
        f = failure(repo(true).askTask("q", AssistantLang.FR, null));
        check("CONFIG (clé/modèle absents) : NOT_CONFIGURED non réessayable", f != null && f.getKind() == AssistantErrorKind.NOT_CONFIGURED && !f.getRetryable());
        serverFails(new FirebaseFunctionsException("x", Code.UNAVAILABLE, null));
        f = failure(repo(true).askTask("q", AssistantLang.FR, null));
        check("UNAVAILABLE : NETWORK réessayable", f != null && f.getKind() == AssistantErrorKind.NETWORK && f.getRetryable());
        serverFails(new FirebaseFunctionsException("x", Code.DEADLINE_EXCEEDED, null));
        check("DEADLINE_EXCEEDED : NETWORK", failure(repo(true).askTask("q", AssistantLang.FR, null)).getKind() == AssistantErrorKind.NETWORK);
        serverFails(new FirebaseFunctionsException("x", Code.UNAUTHENTICATED, null));
        check("UNAUTHENTICATED", failure(repo(true).askTask("q", AssistantLang.FR, null)).getKind() == AssistantErrorKind.UNAUTHENTICATED);
        serverFails(new FirebaseFunctionsException("x", Code.INTERNAL, null));
        check("INTERNAL : UNKNOWN réessayable", failure(repo(true).askTask("q", AssistantLang.FR, null)).getKind() == AssistantErrorKind.UNKNOWN);
        serverFails(new java.io.IOException("pas de réseau"));
        check("IOException (hors ligne) : NETWORK", failure(repo(true).askTask("q", AssistantLang.FR, null)).getKind() == AssistantErrorKind.NETWORK);
        serverFails(new FirebaseFunctionsException("x", Code.RESOURCE_EXHAUSTED, det("RATE", 500)));
        check("attente plafonnée à 60 s", failure(repo(true).askTask("q", AssistantLang.FR, null)).getRetryAfterSec() == 60);
        serverFails(new FirebaseFunctionsException("x", Code.UNAVAILABLE, null));
        check("message d'erreur en arabe si langue AR", failure(repo(true).askTask("q", AssistantLang.AR, null)).getMessage().codePoints().anyMatch(c -> c >= 0x0600 && c <= 0x06FF));

        // 5. garde-fous client : aucun appel serveur
        calls = 0; serverReturns(srv);
        check("question vide : refus local INVALID, sans appel", failure(repo(true).askTask("   ", AssistantLang.FR, null)).getKind() == AssistantErrorKind.INVALID && calls == 0);
        check("question > 500 car. : refus local, sans appel", failure(repo(true).askTask("x".repeat(501), AssistantLang.FR, null)).getKind() == AssistantErrorKind.INVALID && calls == 0);
        check("non connecté : UNAUTHENTICATED, sans appel", failure(repo(false).askTask("Bonjour", AssistantLang.FR, null)).getKind() == AssistantErrorKind.UNAUTHENTICATED && calls == 0);
        check("question de 500 car. acceptée", repo(true).askTask("x".repeat(500), AssistantLang.FR, null).isSuccessful() && calls == 1);

        System.out.println(ko == 0 ? "TOUT OK (" + ok + " contrôles)" : "ECHECS : " + ko);
        System.exit(ko == 0 ? 0 : 1);
    }
}
