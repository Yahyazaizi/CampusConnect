package com.campusconnect.app.data;

import com.google.android.gms.tasks.*;
import com.google.firebase.auth.*;
import com.google.firebase.firestore.*;
import java.lang.reflect.Method;
import java.util.*;

public class Lot2RepoTest {
    static int fails = 0;
    static void check(boolean ok, String name) { System.out.println((ok ? "OK   " : "FAIL ") + name); if (!ok) fails++; }

    static class FakeUser implements FirebaseUser {
        public String getUid() { return "u1"; } public String getEmail() { return "a@b.c"; } public String getDisplayName() { return null; }
        public boolean isEmailVerified() { return false; } public FirebaseUserMetadata getMetadata() { return null; }
        public Task<GetTokenResult> getIdToken(boolean f) { return null; } public Task<Void> updateProfile(UserProfileChangeRequest r) { return null; }
        public Task<Void> sendEmailVerification() { return null; } public Task<Void> reload() { return null; }
    }

    public static void main(String[] a) throws Exception {
        // 1. ignoreFailure : une tâche en échec devient un succès
        Task<Void> f = TaskUtils.ignoreFailure(Tasks.<Void>forException(new RuntimeException("x")));
        check(f.isSuccessful(), "ignoreFailure absorbe l'échec");
        check(TaskUtils.ignoreFailure(Tasks.forResult("v")).isSuccessful(), "ignoreFailure laisse passer le succès");

        // 2. ignoreFailureWithTimeout : tâche jamais terminée -> se termine après le délai, sans échec
        Task<Void> never = new TaskCompletionSource<Void>().getTask();
        long t0 = System.currentTimeMillis();
        Task<Void> timed = TaskUtils.ignoreFailureWithTimeout(never, 300);
        check(!timed.isComplete(), "timeout : pas terminé immédiatement");
        Thread.sleep(600);
        check(timed.isSuccessful(), "timeout : terminé sans erreur après le délai");
        Task<Void> quick = TaskUtils.ignoreFailureWithTimeout(Tasks.<Void>forException(new RuntimeException("x")), 5000);
        check(quick.isSuccessful(), "timeout : une tâche en échec termine tout de suite, sans erreur");

        // 3. Verrou de profil (AuthRepository.withProfileLock) : exécution strictement séquentielle, l'échec ne bloque pas la suite
        Method lock = AuthRepository.class.getDeclaredMethod("withProfileLock", java.util.concurrent.Callable.class);
        lock.setAccessible(true);
        List<String> log = new ArrayList<>();
        TaskCompletionSource<Void> gate1 = new TaskCompletionSource<>();
        @SuppressWarnings("unchecked")
        Task<Void> t1 = (Task<Void>) lock.invoke(null, (java.util.concurrent.Callable<Task<Void>>) () -> { log.add("start1"); return gate1.getTask().continueWith(x -> { log.add("end1"); return (Void) null; }); });
        @SuppressWarnings("unchecked")
        Task<Void> t2 = (Task<Void>) lock.invoke(null, (java.util.concurrent.Callable<Task<Void>>) () -> { log.add("start2"); return Tasks.<Void>forResult(null); });
        check(log.equals(Arrays.asList("start1")), "verrou : la 2e opération attend la fin de la 1re " + log);
        gate1.trySetResult(null);
        check(log.equals(Arrays.asList("start1", "end1", "start2")), "verrou : ordre start1,end1,start2 " + log);
        @SuppressWarnings("unchecked")
        Task<Void> tFail = (Task<Void>) lock.invoke(null, (java.util.concurrent.Callable<Task<Void>>) () -> Tasks.<Void>forException(new IllegalStateException("boom")));
        @SuppressWarnings("unchecked")
        Task<Void> tAfter = (Task<Void>) lock.invoke(null, (java.util.concurrent.Callable<Task<Void>>) () -> { log.add("after-fail"); return Tasks.<Void>forResult(null); });
        check(!tFail.isSuccessful() && tFail.getException() instanceof IllegalStateException, "verrou : l'erreur est propagée à l'appelant");
        check(tAfter.isSuccessful() && log.contains("after-fail"), "verrou : une opération en échec ne bloque pas la suivante");

        // 4. markAllRead : lots de 400, commits séquentiels, 0 id = aucun commit
        final List<Integer> commits = new ArrayList<>();
        final List<TaskCompletionSource<Void>> pending = new ArrayList<>();
        FirebaseFirestore db = new FirebaseFirestore() {
            @Override public CollectionReference collection(String n) { return new CollectionReference() { @Override public DocumentReference document(String id) { return new DocumentReference() { @Override public CollectionReference collection(String n2) { return new CollectionReference() { @Override public DocumentReference document(String id2) { return new DocumentReference(); } }; } }; } }; }
            @Override public WriteBatch batch() {
                return new WriteBatch() {
                    int n = 0;
                    @Override public WriteBatch set(DocumentReference r, Object o, SetOptions s) { n++; return this; }
                    @Override public Task<Void> commit() { commits.add(n); TaskCompletionSource<Void> s = new TaskCompletionSource<>(); pending.add(s); return s.getTask(); }
                };
            }
        };
        FirebaseAuth auth = new FirebaseAuth() { @Override public FirebaseUser getCurrentUser() { return new FakeUser(); } };
        AnnouncementRepository repo = new AnnouncementRepository(db, auth);
        List<String> ids = new ArrayList<>(); for (int i = 0; i < 950; i++) ids.add("a" + i);
        Task<Void> done = repo.markAllReadTask(ids);
        check(commits.equals(Arrays.asList(400)), "markAllRead : 1er lot de 400 seul au départ " + commits);
        pending.get(0).trySetResult(null);
        check(commits.equals(Arrays.asList(400, 400)), "markAllRead : 2e lot après la fin du 1er " + commits);
        pending.get(1).trySetResult(null);
        check(commits.equals(Arrays.asList(400, 400, 150)) && !done.isComplete(), "markAllRead : 3e lot de 150 " + commits);
        pending.get(2).trySetResult(null);
        check(done.isSuccessful(), "markAllRead : terminé avec succès");
        commits.clear();
        check(repo.markAllReadTask(new ArrayList<>()).isSuccessful() && commits.isEmpty(), "markAllRead : liste vide = aucun commit");

        // 5. Offres d'exemple : 6 offres, ids job_1..job_6, état local appliqué
        JobsRepository jobs = new JobsRepository(null, new FirebaseAuth());
        Method sample = JobsRepository.class.getDeclaredMethod("sampleEmsiJobs"); sample.setAccessible(true);
        @SuppressWarnings("unchecked") List<JobOpportunity> list = (List<JobOpportunity>) sample.invoke(jobs);
        check(list.size() == 6, "offres d'exemple : 6 offres");
        StringBuilder ids2 = new StringBuilder(); for (JobOpportunity j : list) ids2.append(j.getId()).append(',');
        check(ids2.toString().equals("job_1,job_2,job_3,job_4,job_5,job_6,"), "offres d'exemple : ids " + ids2);
        check(list.get(0).isBookmarked() && !list.get(1).isBookmarked() && list.get(0).isFeatured() && !list.get(2).isFeatured() && list.get(3).isFeatured(), "offres d'exemple : favoris/mises en avant par défaut");
        check(list.get(3).getContractType().equals(ContractType.CDI.getLabel()) && list.get(5).getCategory().equals(JobCategory.GENIE_CIVIL.getLabel()), "offres d'exemple : types de contrat / catégories");
        check(list.get(0).getPostedAt().getSeconds() - list.get(5).getPostedAt().getSeconds() == 86400L * 5, "offres d'exemple : dates décalées d'un jour par offre");
        check(list.get(0).getCompany().equals("Capgemini Engineering") && list.get(0).getRequirements().size() == 4 && list.get(0).getSkills().size() == 5, "offres d'exemple : entreprise/listes");
        boolean b1 = jobs.toggleBookmark("job_1");
        boolean b2 = jobs.toggleBookmark("job_1");
        check(b1 && !b2, "toggleBookmark : bascule false->true puis true->false (état local d'origine : absent = false)");
        Task<Boolean> ap = jobs.applyJobTask("job_2");
        check(ap.isSuccessful() && ap.getResult(), "applyJob sans utilisateur : renvoie true");
        @SuppressWarnings("unchecked") List<JobOpportunity> list2 = (List<JobOpportunity>) sample.invoke(jobs);
        check(list2.get(1).isApplied() && !list2.get(0).isApplied(), "applyJob : état local reflété dans les offres");

        System.out.println(fails == 0 ? "TOUT OK" : ("ECHECS: " + fails));
        System.exit(fails == 0 ? 0 : 1);
    }
}
