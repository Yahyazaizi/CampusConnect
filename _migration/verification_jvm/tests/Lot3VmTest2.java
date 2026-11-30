package com.campusconnect.app.ui;

import androidx.lifecycle.LiveData;
import com.campusconnect.app.data.*;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.*;

/** Tests de comportement JVM (stubs) des 9 ViewModels Java ajoutés en fin de Lot 3. */
public class Lot3VmTest2 {
    static int fails = 0, total = 0;
    static void check(boolean ok, String name) { total++; System.out.println((ok ? "OK   " : "FAIL ") + name); if (!ok) fails++; }
    static <T> List<T> rec(LiveData<T> d) { List<T> l = new ArrayList<>(); d.observeForever(l::add); return l; }
    static <T> T val(LiveData<T> d) { return d.getValue(); }

    // ------------------------------------------------------------------ fakes
    static class FakeAuth extends AuthRepository {
        Listener<String> auth; int logins, logouts; Task<Void> next = Tasks.forResult(null);
        TaskCompletionSource<Void> pendingLogin;
        @Override public ListenerRegistration listenAuthState(Listener<String> l) { auth = l; return () -> { }; }
        @Override public Task<Void> loginTask(String e, String p) { logins++; if (pendingLogin != null) return pendingLogin.getTask(); return next; }
        @Override public Task<Void> logoutTask() { logouts++; return Tasks.forResult(null); }
        @Override public Task<Void> onSessionStartedTask() { return Tasks.forResult(null); }
    }

    static class FakeChat extends ChatRepository {
        Listener<Loaded<Conversation>> convs; Listener<Conversation> conv; Listener<Loaded<PrivateMessage>> msgs;
        int searches, opens, marks, removed; List<String> sent = new ArrayList<>();
        Task<List<DirectoryEntry>> searchResult = Tasks.forResult(new ArrayList<DirectoryEntry>());
        Task<String> openResult = Tasks.forResult("c1");
        @Override public String getUid() { return "me"; }
        @Override public ListenerRegistration listenConversations(Listener<Loaded<Conversation>> l) { convs = l; return () -> removed++; }
        @Override public ListenerRegistration listenConversation(String id, Listener<Conversation> l) { conv = l; return () -> removed++; }
        @Override public ListenerRegistration listenLatestMessages(String id, Listener<Loaded<PrivateMessage>> l) { msgs = l; return () -> removed++; }
        @Override public Task<List<DirectoryEntry>> searchDirectoryTask(String prefix) { searches++; return searchResult; }
        @Override public Task<String> openConversationTask(String uid) { opens++; return openResult; }
        @Override public Task<Void> markReadTask(String id) { marks++; return Tasks.forResult(null); }
        @Override public void send(String id, String text, java.util.function.Consumer<Throwable> onError) { sent.add(text); }
    }

    static class FakeAi extends AiRepository {
        Task<AssistantReply> next; int asks; String lastChat;
        @Override public Task<AssistantReply> askTask(String q, AssistantLang l, String chatId, String topic) { asks++; lastChat = chatId; return next; }
        @Override public Task<List<AssistantMessage>> loadChatTask(String id) { return Tasks.forResult(new ArrayList<AssistantMessage>()); }
        @Override public ListenerRegistration listenChats(Listener<List<ChatSummary>> l) { return () -> { }; }
    }

    static class FakeSchedule extends ScheduleRepository {
        Listener<Loaded<ScheduleItem>> courses; Listener<Loaded<ExamItem>> exams; int registered;
        @Override public ListenerRegistration listenCourses(Listener<Loaded<ScheduleItem>> l) { courses = l; registered++; return () -> { }; }
        @Override public ListenerRegistration listenExams(Listener<Loaded<ExamItem>> l) { exams = l; registered++; return () -> { }; }
    }

    static class FakeProfiles extends ProfileRepository {
        Listener<UserProfile> profile;
        @Override public ListenerRegistration listenProfile(Listener<UserProfile> l) { profile = l; return () -> { }; }
    }

    static class FakeEvents extends EventsRepository {
        int registers, checkIns; Task<Void> reg = Tasks.forResult(null); Task<CheckInResult> checkIn;
        @Override public String currentUid() { return "me"; }
        @Override public ListenerRegistration listenEvents(Listener<List<Event>> l) { return () -> { }; }
        @Override public ListenerRegistration listenMyRegistrations(Listener<List<EventRegistration>> l) { return () -> { }; }
        @Override public Task<Void> registerTask(String id) { registers++; return reg; }
        @Override public Task<CheckInResult> checkInTask(String id, String tok) { checkIns++; return checkIn; }
    }

    static class FakeAdmin extends AdminRepository {
        List<String> afters = new ArrayList<>(); Task<UsersPage> page;
        @Override public Task<UsersPage> listUsersTask(String search, String after) { afters.add(String.valueOf(after)); return page; }
    }

    static class FakeAnn extends AnnouncementRepository {
        int firstPages, urgents; Task<AnnouncementPage> first; Task<List<Announcement>> urgent = Tasks.forResult(new ArrayList<Announcement>());
        @Override public Task<AnnouncementPage> firstPageTask(int n) { firstPages++; return first; }
        @Override public Task<List<Announcement>> urgentTask() { urgents++; return urgent; }
        @Override public ListenerRegistration listenStates(Listener<Map<String, AnnouncementState>> l) { return () -> { }; }
    }

    static PrivateMessage pm(String id, long sec) { return new PrivateMessage(id, "x", "t" + id, new com.google.firebase.Timestamp(sec, 0)); }

    public static void main(String[] args) throws Exception {
        // ============ AuthViewModel
        FakeAuth ar = new FakeAuth();
        AuthViewModel av = new AuthViewModel(ar);
        check(!av.isLoggedIn() && val(av.getUid()) == null, "auth : déconnecté au départ");
        av.login("", "");
        check(!val(av.getFieldErrors()).isEmpty() && ar.logins == 0, "auth.login invalide : erreurs de champs, aucun appel serveur");
        List<Boolean> loads = rec(av.isLoading());
        av.login("a@b.ma", "secret123");
        check(ar.logins == 1 && loads.equals(Arrays.asList(false, true, false)), "auth.login valide : loading false→true→false " + loads);
        ar.pendingLogin = new TaskCompletionSource<>();
        av.login("a@b.ma", "secret123"); av.login("a@b.ma", "secret123");
        check(ar.logins == 2, "auth : double soumission ignorée pendant le chargement");
        ar.pendingLogin.trySetResult(null);
        ar.pendingLogin = null;
        ar.next = Tasks.forException(new RuntimeException("boom"));
        av.login("a@b.ma", "secret123");
        check(val(av.getError()) != null && !Boolean.TRUE.equals(val(av.isLoading())), "auth : échec => message d'erreur, loading retombe");
        av.clearMessages();
        check(val(av.getError()) == null && val(av.getFieldErrors()).isEmpty(), "auth.clearMessages");
        ar.auth.onValue("u9");
        check(av.isLoggedIn() && "u9".equals(val(av.getUid())), "auth : l'écouteur Firebase pilote uid");
        av.logout();
        check(!av.isLoggedIn() && ar.logouts == 1, "auth.logout : uid null immédiatement, logoutTask appelé");

        // ============ ConversationsViewModel
        FakeChat cr = new FakeChat();
        ConversationsViewModel cvm = new ConversationsViewModel(cr);
        check(Boolean.TRUE.equals(val(cvm.isLoading())), "conversations : chargement initial");
        cr.convs.onValue(new Loaded<>(new ArrayList<Conversation>(), 2));
        check(!val(cvm.isLoading()) && val(cvm.getSkipped()) == 2 && val(cvm.getTotalUnread()) == 0, "conversations : liste publiée, skipped=2, non lus=0");
        cvm.onQueryChange("a");
        check(cr.searches == 0 && !val(cvm.isSearching()), "conversations : 1 lettre => pas de recherche");
        cvm.onQueryChange("ma"); cvm.onQueryChange("mar");
        check(val(cvm.isSearching()) && cr.searches == 0, "conversations : debounce, aucune requête avant 300 ms");
        android.os.Handler.runDelayed();
        check(cr.searches == 1 && !val(cvm.isSearching()), "conversations : une seule requête (les frappes précédentes annulées)");
        List<String> opened = new ArrayList<>();
        cvm.openWith("u2", opened::add);
        check(opened.equals(Collections.singletonList("c1")) && !val(cvm.isOpening()), "conversations.openWith : callback avec l'id, opening retombe");
        cvm.resetSearch();
        check(val(cvm.getQuery()).isEmpty() && val(cvm.getResults()).isEmpty(), "conversations.resetSearch");

        // ============ ConversationViewModel
        FakeChat cr2 = new FakeChat();
        ConversationViewModel cv = new ConversationViewModel("c1", cr2);
        check(Boolean.TRUE.equals(val(cv.isLoading())), "conversation : chargement initial");
        check(!cv.send("   ") && cr2.sent.isEmpty(), "conversation.send : blanc refusé");
        check(cv.send("salut") && cr2.sent.equals(Collections.singletonList("salut")), "conversation.send : texte accepté");
        List<PrivateMessage> first = new ArrayList<>();
        for (int i = 0; i < ChatLimits.PAGE_SIZE; i++) first.add(pm("m" + i, 100 + i));
        cr2.msgs.onValue(new Loaded<>(first, 0));
        check(!val(cv.isLoading()) && val(cv.getHasMore()) && val(cv.getMessages()).size() == ChatLimits.PAGE_SIZE, "conversation : 1re page pleine => hasMore");
        cr2.msgs.onValue(new Loaded<>(Collections.singletonList(pm("m99", 500)), 0));
        check(val(cv.getMessages()).size() == ChatLimits.PAGE_SIZE + 1, "conversation : fusion cumulative (rien ne disparaît)");
        check(cr2.marks == 0, "conversation : inactive => rien marqué comme lu");
        cv.setActive(true);

        // ============ AssistantViewModel
        FakeAi ai = new FakeAi();
        AssistantViewModel avm = new AssistantViewModel(ai);
        avm.ask("   ");
        check(ai.asks == 0, "assistant : question vide ignorée");
        ai.next = Tasks.forResult(new AssistantReply(ReplyStatus.ANSWER, "Bonjour", new ArrayList<String>(), null, "chat7", 5, AssistantLang.FR));
        avm.ask("Horaires de la bibliothèque ?");
        check(ai.asks == 1 && val(avm.getMessages()).size() == 2 && val(avm.getRemaining()) == 5 && !val(avm.isThinking()), "assistant : question + réponse, remaining=5");
        avm.ask("Autre ?");
        check("chat7".equals(ai.lastChat), "assistant : la conversation continue sur le même chatId");
        ai.next = Tasks.forException(new AssistantException(new AssistantFailure(AssistantErrorKind.RATE_LIMIT, "Trop vite", 3)));
        avm.ask("Encore ?");
        check(val(avm.getFailure()) != null && val(avm.getCooldownSec()) == 3, "assistant : RATE_LIMIT => failure + cooldown 3 s");
        int before = ai.asks; avm.ask("pendant la pause");
        check(ai.asks == before, "assistant : envoi bloqué pendant le cooldown");
        android.os.Handler.runDelayed(); android.os.Handler.runDelayed(); android.os.Handler.runDelayed();
        check(val(avm.getCooldownSec()) == 0, "assistant : cooldown décrémenté jusqu'à 0");
        avm.newChat();
        check(val(avm.getMessages()).isEmpty() && val(avm.getFailure()) == null, "assistant.newChat : état remis à zéro");

        // ============ ScheduleViewModel
        FakeSchedule sr = new FakeSchedule(); FakeProfiles pr = new FakeProfiles();
        ScheduleViewModel svm = new ScheduleViewModel(sr, pr);
        check(val(svm.getState()) instanceof ScheduleState.Loading, "schedule : Loading au départ");
        sr.courses.onValue(new Loaded<>(new ArrayList<ScheduleItem>(), 0));
        check(val(svm.getState()) instanceof ScheduleState.Loading, "schedule : attend les deux sources (combine)");
        sr.exams.onValue(new Loaded<>(new ArrayList<ExamItem>(), 1));
        check(val(svm.getState()) instanceof ScheduleState.Ready && ((ScheduleState.Ready) val(svm.getState())).getData().getSkippedDocs() == 1, "schedule : Ready, skipped cumulés");
        sr.courses.onError(new RuntimeException("x"));
        check(val(svm.getState()) instanceof ScheduleState.Error, "schedule : erreur => Error");
        sr.exams.onValue(new Loaded<>(new ArrayList<ExamItem>(), 0));
        check(val(svm.getState()) instanceof ScheduleState.Error, "schedule : flux terminé, valeurs suivantes ignorées");
        svm.retry();
        check(val(svm.getState()) instanceof ScheduleState.Loading && sr.registered == 4, "schedule.retry : Loading + nouvelles écoutes");
        UserProfile up = new UserProfile(); up.setFiliere(" 3IIR "); up.setAnneeEtude(3); up.setGroupe("G1");
        pr.profile.onValue(up);
        check("3IIR".equals(val(svm.getFilter()).getFiliere()) && val(svm.getFilter()).getAnnee() == 3, "schedule : filtre pré-rempli depuis le profil (trim)");
        svm.setTab(ScheduleTab.WEEK); svm.shiftDate(7);
        check(val(svm.getTab()) == ScheduleTab.WEEK, "schedule.setTab");

        // ============ EventsViewModel
        FakeEvents er = new FakeEvents(); EventsViewModel evm = new EventsViewModel(er);
        TaskCompletionSource<Void> slow = new TaskCompletionSource<>(); er.reg = slow.getTask();
        evm.register("e1"); evm.register("e2");
        check(er.registers == 1 && "e1".equals(val(evm.getBusyEventId())), "events : un seul appel à la fois (pas de double clic)");
        slow.trySetResult(null);
        check(val(evm.getBusyEventId()) == null && "Inscription confirmée ✅".equals(val(evm.getMessage())), "events.register : message de succès, busy retombe");
        er.checkIn = Tasks.forResult(new CheckInResult("Sara", 1L));
        String qr = QrPayload.encode("abcdefghijklmnopqrstuvwxyz012345");
        evm.onScanned("e1", qr); evm.onScanned("e1", qr);
        check(er.checkIns == 1 && val(evm.getScannedCount()) == 1, "events.onScanned : même QR relu < 4 s ignoré");
        evm.onScanned("e1", "pas-un-qr");
        check(er.checkIns == 1 && val(evm.getScanFeedback()) != null && val(evm.getScanSeq()) == 2, "events.onScanned : QR invalide => retour visuel sans appel serveur");
        evm.createEvent("", "", "", "", "", "", "", null);
        check(!val(evm.getCreateErrors()).isEmpty() && !val(evm.isCreating()), "events.createEvent : formulaire invalide => erreurs, rien envoyé");
        evm.loadQr("e1");
        check(val(evm.getQr()) instanceof QrState.Failed || val(evm.getQr()) instanceof QrState.Loading, "events.loadQr : état QR mis à jour");
        evm.clearQr();
        check(val(evm.getQr()) instanceof QrState.Idle, "events.clearQr : Idle");

        // ============ AdminViewModel
        FakeAdmin adr = new FakeAdmin(); AdminViewModel adm = new AdminViewModel(adr);
        AdminUser u1 = new AdminUser("a", "A", "a@x", Role.ETUDIANT, ""), u2 = new AdminUser("b", "B", "b@x", Role.ETUDIANT, "");
        adr.page = Tasks.forResult(new UsersPage(Arrays.asList(u1, u2), "cur1"));
        adm.searchUsers("  x ");
        check(val(adm.getUsers()).size() == 2 && "cur1".equals(val(adm.getUsersNext())) && adr.afters.equals(Collections.singletonList("null")), "admin.searchUsers : 1re page sans curseur");
        adr.page = Tasks.forResult(new UsersPage(Arrays.asList(u2, new AdminUser("c", "C", "c@x", Role.ETUDIANT, "")), null));
        adm.loadMoreUsers();
        check(val(adm.getUsers()).size() == 3 && adr.afters.get(1).equals("cur1") && val(adm.getUsersNext()) == null, "admin.loadMoreUsers : curseur transmis, doublons retirés (distinctBy uid)");
        adm.delete(AdminSection.values()[0], "id1");

        // ============ AnnouncementsViewModel
        FakeAnn anr = new FakeAnn();
        TaskCompletionSource<List<Announcement>> urgentSlow = new TaskCompletionSource<>();
        anr.urgent = urgentSlow.getTask();
        anr.first = Tasks.forResult(new AnnouncementPage(new ArrayList<Announcement>(), (DocumentSnapshot) null, false, 3));
        AnnouncementsViewModel anm = new AnnouncementsViewModel(anr);
        check(val(anm.getSkipped()) == 3 && Boolean.TRUE.equals(val(anm.isLoading())), "annonces : page lue mais loading maintenu jusqu'à la fin de urgent() (comme Kotlin)");
        urgentSlow.trySetResult(new ArrayList<Announcement>());
        check(!val(anm.isLoading()) && anr.urgents == 1, "annonces : loading retombe après urgent()");
        anm.loadMore();
        check(anr.firstPages == 1, "annonces.loadMore : sans curseur ni hasMore => aucun appel");
        check(anm.find("zz") == null && !anm.isMissing("zz"), "annonces.find / isMissing sur id inconnu non chargé");

        // ============ ProfileViewModel
        FakeProfiles pr2 = new FakeProfiles();
        ProfileViewModel pvm = new ProfileViewModel(pr2, new AuthRepository());
        pvm.save("", "", "", "", "");
        check(!val(pvm.getFieldErrors()).isEmpty() && !val(pvm.isSaving()), "profile.save invalide : erreurs de champs, aucun envoi");
        pvm.loadPhoto("");
        check(val(pvm.getPhoto()) == null, "profile.loadPhoto vide => pas de photo");
        pvm.clearMessages();
        check(val(pvm.getFieldErrors()).isEmpty(), "profile.clearMessages");

        System.out.println(fails == 0 ? "TOUT OK (" + total + " contrôles)" : "ÉCHECS : " + fails + " / " + total);
        if (fails != 0) System.exit(1);
    }
}
