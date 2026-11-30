package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class JobsRepository {
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    private final Map<String, Boolean> localBookmarks = new ConcurrentHashMap<>();
    private final Map<String, Boolean> localApplications = new ConcurrentHashMap<>();

    public JobsRepository() {
        this(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance());
    }

    public JobsRepository(FirebaseFirestore db, FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    private String uid() {
        FirebaseUser u = auth.getCurrentUser();
        return u == null || u.getUid() == null ? "" : u.getUid();
    }

    /** Copie d'une offre avec l'état local (favori / candidature) appliqué ; ancien {@code copy(id, isBookmarked, isApplied)}. */
    private JobOpportunity withLocalState(JobOpportunity j, String id) {
        Boolean bookmarked = localBookmarks.get(id);
        Boolean applied = localApplications.get(id);
        return new JobOpportunity(id, j.getTitle(), j.getCompany(), j.getCompanyLogoUrl(), j.getLocation(), j.getContractType(),
                j.getCategory(), j.getPostedAt(), j.getDescription(), j.getRequirements(), j.getSkills(), j.getSalary(),
                j.isFeatured(), bookmarked != null ? bookmarked : j.isBookmarked(), applied != null ? applied : j.isApplied());
    }

    /** Offres d'emploi & stages triées par date. Jamais d'erreur : sans données Firestore, les offres partenaires EMSI sont renvoyées. */
    public ListenerRegistration listenJobs(final Listener<List<JobOpportunity>> listener) {
        return db.collection("jobs")
                .orderBy("postedAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null || snapshot.isEmpty()) {
                        // Si Firestore n'a pas encore la collection jobs, renvoyer les offres partenaires EMSI
                        listener.onValue(sampleEmsiJobs());
                        return;
                    }
                    List<JobOpportunity> list = new ArrayList<>();
                    for (DocumentSnapshot d : snapshot.getDocuments()) {
                        JobOpportunity j = d.toObject(JobOpportunity.class);
                        if (j != null) list.add(withLocalState(j, d.getId()));
                    }
                    listener.onValue(list.isEmpty() ? sampleEmsiJobs() : list);
                });
    }

    /** Une offre par identifiant (Firestore puis offres de démonstration) ; null si introuvable. */
    public Task<JobOpportunity> getJobByIdTask(final String id) {
        return db.collection("jobs").document(id).get().continueWithTask(t -> {
            if (t.isSuccessful()) {
                try {
                    DocumentSnapshot doc = t.getResult();
                    JobOpportunity job = doc.toObject(JobOpportunity.class);
                    if (job != null) return Tasks.forResult(withLocalState(job, id));
                } catch (Exception ignored) {
                    // illisible : on retombe sur les offres de démonstration
                }
            }
            return Tasks.forResult(sampleById(id));
        });
    }

    @Nullable
    private JobOpportunity sampleById(String id) {
        for (JobOpportunity j : sampleEmsiJobs()) if (j.getId().equals(id)) return j;
        return null;
    }

    public boolean toggleBookmark(String jobId) {
        Boolean cur = localBookmarks.get(jobId);
        boolean newStatus = !(cur != null && cur);
        localBookmarks.put(jobId, newStatus);
        String uid = uid();
        if (!uid.isEmpty()) {
            try {
                Map<String, Object> data = new HashMap<>();
                data.put("bookmarkedAt", Timestamp.now());
                data.put("active", newStatus);
                db.collection("users").document(uid).collection("jobBookmarks").document(jobId).set(data);
            } catch (Exception ignored) {
                // comme runCatching : l'échec n'empêche pas le favori local
            }
        }
        return newStatus;
    }

    public Task<Boolean> applyJobTask(String jobId) {
        return applyJobTask(jobId, "");
    }

    public Task<Boolean> applyJobTask(String jobId, String cvNote) {
        localApplications.put(jobId, true);
        String uid = uid();
        if (uid.isEmpty()) return Tasks.forResult(true);
        Map<String, Object> data = new HashMap<>();
        data.put("applicantUid", uid);
        data.put("appliedAt", Timestamp.now());
        data.put("note", cvNote);
        Task<Void> write;
        try {
            write = db.collection("jobs").document(jobId).collection("applications").document(uid).set(data);
        } catch (Exception e) {
            return Tasks.forResult(true);
        }
        return TaskUtils.ignoreFailure(write).continueWith(x -> true);
    }

    private Boolean bm(String id, boolean fallback) {
        Boolean b = localBookmarks.get(id);
        return b != null ? b : fallback;
    }

    private JobOpportunity sample(String id, String title, String location, ContractType contract, JobCategory category,
                                  Timestamp now, int daysAgo, String description, List<String> requirements,
                                  List<String> skills, String salary, boolean featured, boolean defaultBookmarked, String company) {
        Boolean applied = localApplications.get(id);
        return new JobOpportunity(id, title, company, "", location, contract.getLabel(), category.getLabel(),
                new Timestamp(now.getSeconds() - 86400L * daysAgo, 0), description, requirements, skills, salary,
                featured, bm(id, defaultBookmarked), applied != null ? applied : false);
    }

    private List<JobOpportunity> sampleEmsiJobs() {
        Timestamp now = Timestamp.now();
        List<JobOpportunity> jobs = new ArrayList<>();
        jobs.add(sample("job_1", "Développeur Mobile Android Kotlin / Jetpack Compose", "Casablanca (Nearshore)",
                ContractType.STAGE_PFE, JobCategory.INFORMATIQUE, now, 1,
                "Dans le cadre de l'expansion de notre pôle mobile, nous recrutons un stagiaire PFE pour participer au développement et à l'architecture d'applications Android modernes en Jetpack Compose, Clean Architecture et Coroutines.",
                Arrays.asList("Étudiant en 5ème année Ingénierie Informatique EMSI", "Maîtrise de Kotlin et principes orientés objet", "Connaissance des composants Jetpack Compose et Coroutines", "Esprit d'équipe et rigueur technique"),
                Arrays.asList("Kotlin", "Jetpack Compose", "Coroutines", "Clean Architecture", "Git"),
                "Gratification de Stage + Embauche CDI", true, true, "Capgemini Engineering"));
        jobs.add(sample("job_2", "Ingénieur Cloud, DevOps & CI/CD", "Rabat (Technopolis)",
                ContractType.STAGE_PFE, JobCategory.INFORMATIQUE, now, 2,
                "Conception et automatisation de pipelines d'intégration et de déploiement continu (CI/CD) sur AWS et Kubernetes pour nos grands comptes internationaux.",
                Arrays.asList("Étudiant EMSI spécialité 5IIR / Réseaux & Cloud", "Notions solides sur Docker, Kubernetes et Terraform", "Maîtrise de Linux et scripting Bash/Python"),
                Arrays.asList("Docker", "Kubernetes", "AWS", "GitHub Actions", "Terraform"),
                "Gratification attractive", true, false, "Atos Morocco"));
        jobs.add(sample("job_3", "Data Analyst & Machine Learning Intern", "Casablanca / Ben Guerir",
                ContractType.STAGE_PFE, JobCategory.IA_DATA, now, 3,
                "Analyse et modélisation de données industrielles massives à l'aide d'algorithmes de Machine Learning pour l'optimisation des procédés de production.",
                Arrays.asList("Élève ingénieur EMSI (Modélisation, Data Science)", "Excellente maîtrise de Python (Pandas, Scikit-Learn, PyTorch)", "Connaissance des bases SQL et Big Data"),
                Arrays.asList("Python", "Pandas", "Scikit-Learn", "SQL", "PowerBI"),
                "Gratification de stage", false, false, "OCP Group"));
        jobs.add(sample("job_4", "Ingénieur Cybersécurité & Auditeur SOC", "Casablanca (Shorex)",
                ContractType.CDI, JobCategory.RESEAUX, now, 4,
                "Surveillance, détection et réponse aux incidents de sécurité sur notre Security Operations Center. Analyse des vulnérabilités et audits de conformité.",
                Arrays.asList("Diplôme d'ingénieur d'État EMSI en Réseaux & Sécurité", "Connaissance des protocoles réseau et outils SIEM (Splunk, QRadar)", "Certifications type CEH ou Security+ appréciées"),
                Arrays.asList("Cybersecurity", "SIEM", "Pentesting", "Network Security", "Linux"),
                "Selon profil + Avantages groupe", true, false, "DXC Technology"));
        jobs.add(sample("job_5", "Stagiaire Développeur Full-Stack Java / React", "Casablanca (Casa Anfa)",
                ContractType.STAGE_TECHNIQUE, JobCategory.INFORMATIQUE, now, 5,
                "Participation au développement d'applications web d'entreprise avec Spring Boot en backend et React/TypeScript en frontend.",
                Arrays.asList("Étudiant EMSI 3ème ou 4ème année", "Bases solides en Java/Spring Boot et JavaScript/TypeScript", "Bases de données relationnelles PostgreSQL/MySQL"),
                Arrays.asList("Java", "Spring Boot", "React", "TypeScript", "PostgreSQL"),
                "Stage rémunéré", false, false, "Oracle Morocco R&D"));
        jobs.add(sample("job_6", "Ingénieur Structure & BTP - Bureau d'Études", "Rabat",
                ContractType.STAGE_PFE, JobCategory.GENIE_CIVIL, now, 6,
                "Dimensionnement de structures en béton armé et charpente métallique pour des projets d'infrastructure d'envergure nationale.",
                Arrays.asList("Étudiant EMSI Génie Civil 5ème année", "Maîtrise d'AutoCAD, Robot Structural Analysis, CBS", "Rigueur et respect des normes BAEL/Eurocodes"),
                Arrays.asList("Génie Civil", "Béton Armé", "AutoCAD", "Robot Structural", "BIM"),
                "Gratification de stage", false, false, "Novec (Groupe CDG)"));
        return jobs;
    }
}
