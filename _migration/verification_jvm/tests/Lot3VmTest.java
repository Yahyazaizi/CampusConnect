package com.campusconnect.app.ui;

import androidx.lifecycle.LiveData;
import com.campusconnect.app.data.*;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.*;

/** Tests de comportement JVM (stubs androidx/Firebase) des ViewModels Java du Lot 3. */
public class Lot3VmTest {
    static int fails = 0;
    static void check(boolean ok, String name) { System.out.println((ok ? "OK   " : "FAIL ") + name); if (!ok) fails++; }
    static <T> List<T> rec(LiveData<T> d) { List<T> l = new ArrayList<>(); d.observeForever(l::add); return l; }

    static class FakeCampusRepo extends CampusRepository {
        Listener<List<ChatMessage>> chat; int registered, removed; List<String> sent = new ArrayList<>();
        Task<?> nextJoin = Tasks.forResult("ok"); RuntimeException throwOnCreate;
        @Override public ListenerRegistration listenMessages(String room, Listener<List<ChatMessage>> l) { chat = l; registered++; return () -> removed++; }
        @Override public Task<?> sendMessageTask(String room, String text) { sent.add(room + ":" + text); return Tasks.forResult("ok"); }
        @Override public Task<?> joinRideTask(String id) { return nextJoin; }
        @Override public Task<?> createRideTask(String a, String b, long t, int s) { if (throwOnCreate != null) throw throwOnCreate; return nextJoin; }
        @Override public String currentUid() { return "u42"; }
    }

    static JobOpportunity job(String id, String title, String company, String loc, String contract, String cat, boolean bm, String... skills) {
        return new JobOpportunity(id, title, company, "", loc, contract, cat, new Timestamp(1, 0), "d", new ArrayList<>(), Arrays.asList(skills), "", false, bm, false);
    }

    public static void main(String[] a) throws Exception {
        // ---- ListenerLiveData (≈ catch{emptyList}.stateIn(WhileSubscribed(5000), emptyList())) ----
        FakeCampusRepo repo = new FakeCampusRepo();
        ChatViewModel chat = new ChatViewModel(repo);
        check(chat.getMessages().getValue().isEmpty(), "chat : valeur initiale = liste vide");
        check(repo.registered == 0, "chat : aucune écoute tant que personne n'observe");
        android.os.Handler.runDelayed();
        Observer0 o1 = new Observer0(); chat.getMessages().observeForever(o1);
        check(repo.registered == 1, "chat : l'écoute démarre à la 1re observation");
        ChatMessage m = new ChatMessage(); m.setText("salut");
        repo.chat.onValue(Collections.singletonList(m));
        check(chat.getMessages().getValue().size() == 1 && "salut".equals(chat.getMessages().getValue().get(0).getText()), "chat : valeur publiée");
        chat.getMessages().removeObserver(o1);
        check(android.os.Handler.pending() == 1 && repo.removed == 0, "chat : arrêt différé (pas immédiat) à la perte du dernier observateur");
        chat.getMessages().observeForever(o1);
        check(android.os.Handler.pending() == 0 && repo.registered == 1, "chat : ré-observation < 5 s annule l'arrêt, pas de nouvelle écoute");
        chat.getMessages().removeObserver(o1); android.os.Handler.runDelayed();
        check(repo.removed == 1, "chat : écoute retirée après le délai de 5 s");
        check(chat.getMessages().getValue().size() == 1, "chat : dernière valeur conservée sans écoute");
        chat.getMessages().observeForever(o1);
        check(repo.registered == 2, "chat : nouvelle observation => nouvelle écoute");
        repo.chat.onError(new RuntimeException("x"));
        check(chat.getMessages().getValue().isEmpty(), "chat : erreur => liste vide (catch { emit(emptyList()) })");
        chat.getMessages().removeObserver(o1); android.os.Handler.runDelayed();
        chat.getMessages().observeForever(o1);
        check(repo.registered == 3, "chat : après erreur, un nouvel abonné relance l'écoute");

        // ---- ChatViewModel.send / uid ----
        chat.send("   "); chat.send("");
        check(repo.sent.isEmpty(), "chat.send : texte vide/blanc ignoré");
        chat.send("bonjour");
        check(repo.sent.equals(Collections.singletonList("general:bonjour")), "chat.send : envoi dans la salle 'general'");
        check("u42".equals(chat.getUid()), "chat.uid = repo.currentUid()");

        // ---- CampusViewModel : messages de trajet ----
        NewsRepository news = new NewsRepository(RestConfigParser.parse("", true));
        FakeCampusRepo r2 = new FakeCampusRepo();
        CampusViewModel cv = new CampusViewModel(r2, news);
        List<String> msgs = rec(cv.getRideMessage());
        r2.nextJoin = Tasks.forResult("ok"); cv.joinRide("r1");
        check(msgs.equals(Arrays.asList(null, "Envoi de la demande...", "Demande envoyée au conducteur.")), "joinRide : Envoi… puis succès " + msgs);
        msgs.clear(); r2.nextJoin = Tasks.forException(new RuntimeException("Trajet complet")); cv.joinRide("r1");
        check(msgs.equals(Arrays.asList("Envoi de la demande...", "Trajet complet")), "joinRide : échec => message de l'exception " + msgs);
        msgs.clear(); r2.nextJoin = Tasks.forException(new RuntimeException((String) null)); cv.joinRide("r1");
        check(msgs.equals(Arrays.asList("Envoi de la demande...", "Impossible d'envoyer la demande.")), "joinRide : échec sans message => texte par défaut");
        msgs.clear(); r2.nextJoin = Tasks.forResult("ok"); cv.createRide("A", "B", 1L, 3);
        check(msgs.equals(Arrays.asList("Publication en cours...", "Trajet publié.")), "createRide : succès " + msgs);
        msgs.clear(); r2.nextJoin = Tasks.forException(new RuntimeException((String) null)); cv.createRide("A", "B", 1L, 3);
        check(msgs.equals(Arrays.asList("Publication en cours...", "Impossible de publier le trajet.")), "createRide : défaut d'échec");
        msgs.clear(); r2.throwOnCreate = new IllegalStateException("sync"); cv.createRide("A", "B", 1L, 3);
        check(msgs.equals(Arrays.asList("Publication en cours...", "sync")), "createRide : exception synchrone traitée comme runCatching");
        msgs.clear(); cv.clearRideMessage();
        check(msgs.equals(Collections.singletonList(null)), "clearRideMessage => null");
        check("u42".equals(cv.getUid()), "campus.uid");

        // ---- CampusViewModel : actualités ----
        Thread.sleep(200); // loadNews() du constructeur (NOT_CONFIGURED => aucune erreur affichée)
        check(cv.getNewsError().getValue() == null && cv.getNews().getValue().isEmpty(), "news : non configuré => ni liste ni erreur");
        List<NewsItem> items = Arrays.asList(new NewsItem("t", "https://x"));
        cv.applyNews(new ApiResult.Success<NewsMapping>(new NewsMapping(items, 0)));
        check(cv.getNews().getValue().equals(items) && cv.getNewsError().getValue() == null, "news : succès => liste, erreur effacée");
        cv.applyNews(new ApiResult.Failure<NewsMapping>(ApiErrors.fromHttp(500)));
        check(cv.getNewsError().getValue() != null && !cv.getNewsError().getValue().isEmpty(), "news : erreur HTTP => message affiché");
        check(cv.getNews().getValue().equals(items), "news : la liste précédente est conservée en cas d'erreur (comme avant)");
        cv.applyNews(new ApiResult.Failure<NewsMapping>(ApiErrors.notConfigured));
        check(cv.getNewsError().getValue() == null, "news : NOT_CONFIGURED => pas d'erreur");

        // ---- JobsViewModel ----
        List<String> bm = new ArrayList<>();
        JobsRepository jr = new JobsRepository(null, null) {
            @Override public boolean toggleBookmark(String id) { bm.add(id); return true; }
            @Override public Task<Boolean> applyJobTask(String id, String note) { bm.add("apply:" + id + ":" + note); return Tasks.forResult(true); }
        };
        JobsViewModel jv = new JobsViewModel(jr);
        List<JobOpportunity> all = Arrays.asList(
            job("1", "Stage Android", "Capgemini", "Casablanca", "Stage PFE", JobCategory.INFORMATIQUE.getLabel(), true, "Kotlin", "Java"),
            job("2", "Data Analyst", "OCP", "Rabat", "CDI", JobCategory.IA_DATA.getLabel(), false, "Python"),
            job("3", "Ingénieur Réseaux", "Orange", "Casablanca", "CDD", JobCategory.RESEAUX.getLabel(), false, "CISCO"));
        check(jv.filterJobs(all).size() == 3, "jobs : sans filtre => 3 offres");
        jv.onSearchQueryChange("capGEMini");  check(ids(jv.filterJobs(all)).equals("1"), "jobs : recherche société (insensible à la casse)");
        jv.onSearchQueryChange("python");     check(ids(jv.filterJobs(all)).equals("2"), "jobs : recherche dans les compétences");
        jv.onSearchQueryChange("casablanca"); check(ids(jv.filterJobs(all)).equals("1,3"), "jobs : recherche lieu");
        jv.onSearchQueryChange("   ");        check(jv.filterJobs(all).size() == 3, "jobs : requête blanche = pas de filtre");
        jv.onSearchQueryChange("");
        jv.onCategorySelect(JobCategory.IA_DATA.getLabel().toUpperCase()); check(ids(jv.filterJobs(all)).equals("2"), "jobs : catégorie insensible à la casse");
        jv.onCategorySelect(JobCategory.ALL.getLabel());
        jv.onContractTypeSelect("cdi"); check(ids(jv.filterJobs(all)).equals("2"), "jobs : type de contrat");
        jv.onContractTypeSelect("cdi"); check(jv.getSelectedContractType().getValue() == null, "jobs : re-sélection du même contrat => désélection");
        jv.toggleBookmarksOnly(); check(ids(jv.filterJobs(all)).equals("1") && Boolean.TRUE.equals(jv.getBookmarksOnly().getValue()), "jobs : favoris seulement");
        jv.toggleBookmarksOnly(); check(Boolean.FALSE.equals(jv.getBookmarksOnly().getValue()), "jobs : toggle favoris (retour)");
        jv.toggleBookmark("2"); check(bm.contains("2"), "jobs : toggleBookmark délégué au repository");
        List<Boolean> applying = rec(jv.isApplying()); List<String> succ = rec(jv.getApplicationSuccessMessage()); int[] done = {0};
        jv.applyToJob("2", "cv", () -> done[0]++);
        check(applying.equals(Arrays.asList(false, true, false)), "jobs.apply : isApplying true puis false " + applying);
        check("Votre candidature a été transmise avec succès !".equals(jv.getApplicationSuccessMessage().getValue()), "jobs.apply : message de succès");
        check(done[0] == 1 && bm.contains("apply:2:cv"), "jobs.apply : onDone appelé, note transmise");
        jv.applyToJob("3"); check(bm.contains("apply:3:"), "jobs.apply : note par défaut = \"\"");
        jv.applyToJob("4", () -> done[0]++); check(done[0] == 2, "jobs.apply : surcharge (id, Runnable) pour la lambda finale Kotlin");
        jv.setSuccessMessage("Candidature envoyée avec succès à X !"); jv.dismissSuccessMessage();
        check(jv.getApplicationSuccessMessage().getValue() == null, "jobs : dismissSuccessMessage");

        // ---- NotificationsViewModel ----
        NotificationsViewModel nv = new NotificationsViewModel();
        List<CampusNotification> ns = nv.getNotifications().getValue();
        check(ns.size() == 5 && ns.get(0).getId().equals("n_1") && ns.get(4).getId().equals("n_5"), "notifs : 5 notifications n_1..n_5");
        check(nv.getUnreadCount().getValue() == 2, "notifs : 2 non lues au départ");
        long now = Timestamp.now().getSeconds();
        check(Math.abs((now - ns.get(0).getTimestamp().getSeconds()) - 7200) <= 2 && Math.abs((now - ns.get(4).getTimestamp().getSeconds()) - 259200) <= 2, "notifs : dates relatives (−2 h … −3 j)");
        List<List<CampusNotification>> seen = rec(nv.getNotifications());
        nv.markAsRead("n_1");
        check(nv.getUnreadCount().getValue() == 1 && nv.getNotifications().getValue().get(0).isRead(), "notifs : markAsRead(n_1)");
        check(seen.size() == 2 && seen.get(0) != seen.get(1), "notifs : nouvelle liste publiée (déclenche la recomposition)");
        nv.markAsRead("inconnu"); check(seen.size() == 2, "notifs : id inconnu => aucun changement");
        nv.markAllAsRead(); check(nv.getUnreadCount().getValue() == 0, "notifs : markAllAsRead");
        check(nv.getNotifications().getValue().get(1).getTitle().equals("Maintenance réseau Wi-Fi Campus") && nv.getNotifications().getValue().get(1).getType() == NotificationType.ANNOUNCEMENT, "notifs : contenu conservé");
        nv.setFilter(NotificationType.JOB); check(nv.getSelectedFilter().getValue() == NotificationType.JOB, "notifs : filtre JOB");
        nv.setFilter(NotificationType.JOB); check(nv.getSelectedFilter().getValue() == null, "notifs : même filtre => désactivé");
        nv.setFilter(null); check(nv.getSelectedFilter().getValue() == null, "notifs : setFilter(null)");

        System.out.println(fails == 0 ? "TOUT OK" : fails + " ECHEC(S)");
        System.exit(fails == 0 ? 0 : 1); // TaskUtils.IO : threads non-daemon
    }

    static String ids(List<JobOpportunity> l) { StringBuilder b = new StringBuilder(); for (JobOpportunity j : l) { if (b.length() > 0) b.append(','); b.append(j.getId()); } return b.toString(); }

    static class Observer0 implements androidx.lifecycle.Observer<Object> { public void onChanged(Object v) {} }
}
