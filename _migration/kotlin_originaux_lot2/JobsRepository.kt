package com.campusconnect.app.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

class JobsRepository {
    private val db = Firebase.firestore
    private val auth = Firebase.auth
    private val uid get() = auth.currentUser?.uid.orEmpty()

    private val localBookmarks = ConcurrentHashMap<String, Boolean>()
    private val localApplications = ConcurrentHashMap<String, Boolean>()

    /** Offres d'emploi & stages filtrables et triées par date. */
    fun jobs(): Flow<List<JobOpportunity>> = callbackFlow {
        val registration = db.collection("jobs")
            .orderBy("postedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || snapshot.isEmpty) {
                    // Si Firestore n'a pas encore la collection jobs, renvoyer les offres partenaires EMSI
                    trySend(sampleEmsiJobs())
                    return@addSnapshotListener
                }
                val list = snapshot.documents.mapNotNull { d ->
                    val j = d.toObject(JobOpportunity::class.java)?.copy(id = d.id)
                    j?.copy(
                        isBookmarked = localBookmarks[j.id] ?: j.isBookmarked,
                        isApplied = localApplications[j.id] ?: j.isApplied
                    )
                }
                trySend(if (list.isEmpty()) sampleEmsiJobs() else list)
            }
        awaitClose { registration.remove() }
    }

    suspend fun getJobById(id: String): JobOpportunity? {
        return try {
            val doc = db.collection("jobs").document(id).get().await()
            val job = doc.toObject(JobOpportunity::class.java)?.copy(id = doc.id)
            job?.copy(
                isBookmarked = localBookmarks[id] ?: job.isBookmarked,
                isApplied = localApplications[id] ?: job.isApplied
            ) ?: sampleEmsiJobs().firstOrNull { it.id == id }
        } catch (e: Exception) {
            sampleEmsiJobs().firstOrNull { it.id == id }
        }
    }

    fun toggleBookmark(jobId: String): Boolean {
        val current = localBookmarks[jobId] ?: false
        val newStatus = !current
        localBookmarks[jobId] = newStatus
        if (uid.isNotEmpty()) {
            runCatching {
                db.collection("users").document(uid).collection("jobBookmarks").document(jobId)
                    .set(mapOf("bookmarkedAt" to com.google.firebase.Timestamp.now(), "active" to newStatus))
            }
        }
        return newStatus
    }

    suspend fun applyJob(jobId: String, cvNote: String = ""): Boolean {
        localApplications[jobId] = true
        if (uid.isNotEmpty()) {
            runCatching {
                db.collection("jobs").document(jobId).collection("applications").document(uid)
                    .set(
                        mapOf(
                            "applicantUid" to uid,
                            "appliedAt" to com.google.firebase.Timestamp.now(),
                            "note" to cvNote
                        )
                    ).await()
            }
        }
        return true
    }

    private fun sampleEmsiJobs(): List<JobOpportunity> {
        val now = com.google.firebase.Timestamp.now()
        val oneDay = 86400L
        return listOf(
            jobOpportunity(
                id = "job_1",
                title = "Développeur Mobile Android Kotlin / Jetpack Compose",
                company = "Capgemini Engineering",
                companyLogoUrl = "",
                location = "Casablanca (Nearshore)",
                contractType = ContractType.STAGE_PFE.label,
                category = JobCategory.INFORMATIQUE.label,
                postedAt = com.google.firebase.Timestamp(now.seconds - oneDay * 1, 0),
                description = "Dans le cadre de l'expansion de notre pôle mobile, nous recrutons un stagiaire PFE pour participer au développement et à l'architecture d'applications Android modernes en Jetpack Compose, Clean Architecture et Coroutines.",
                requirements = listOf(
                    "Étudiant en 5ème année Ingénierie Informatique EMSI",
                    "Maîtrise de Kotlin et principes orientés objet",
                    "Connaissance des composants Jetpack Compose et Coroutines",
                    "Esprit d'équipe et rigueur technique"
                ),
                skills = listOf("Kotlin", "Jetpack Compose", "Coroutines", "Clean Architecture", "Git"),
                salary = "Gratification de Stage + Embauche CDI",
                isFeatured = true,
                isBookmarked = localBookmarks["job_1"] ?: true,
                isApplied = localApplications["job_1"] ?: false
            ),
            jobOpportunity(
                id = "job_2",
                title = "Ingénieur Cloud, DevOps & CI/CD",
                company = "Atos Morocco",
                companyLogoUrl = "",
                location = "Rabat (Technopolis)",
                contractType = ContractType.STAGE_PFE.label,
                category = JobCategory.INFORMATIQUE.label,
                postedAt = com.google.firebase.Timestamp(now.seconds - oneDay * 2, 0),
                description = "Conception et automatisation de pipelines d'intégration et de déploiement continu (CI/CD) sur AWS et Kubernetes pour nos grands comptes internationaux.",
                requirements = listOf(
                    "Étudiant EMSI spécialité 5IIR / Réseaux & Cloud",
                    "Notions solides sur Docker, Kubernetes et Terraform",
                    "Maîtrise de Linux et scripting Bash/Python"
                ),
                skills = listOf("Docker", "Kubernetes", "AWS", "GitHub Actions", "Terraform"),
                salary = "Gratification attractive",
                isFeatured = true,
                isBookmarked = localBookmarks["job_2"] ?: false,
                isApplied = localApplications["job_2"] ?: false
            ),
            jobOpportunity(
                id = "job_3",
                title = "Data Analyst & Machine Learning Intern",
                company = "OCP Group",
                companyLogoUrl = "",
                location = "Casablanca / Ben Guerir",
                contractType = ContractType.STAGE_PFE.label,
                category = JobCategory.IA_DATA.label,
                postedAt = com.google.firebase.Timestamp(now.seconds - oneDay * 3, 0),
                description = "Analyse et modélisation de données industrielles massives à l'aide d'algorithmes de Machine Learning pour l'optimisation des procédés de production.",
                requirements = listOf(
                    "Élève ingénieur EMSI (Modélisation, Data Science)",
                    "Excellente maîtrise de Python (Pandas, Scikit-Learn, PyTorch)",
                    "Connaissance des bases SQL et Big Data"
                ),
                skills = listOf("Python", "Pandas", "Scikit-Learn", "SQL", "PowerBI"),
                salary = "Gratification de stage",
                isFeatured = false,
                isBookmarked = localBookmarks["job_3"] ?: false,
                isApplied = localApplications["job_3"] ?: false
            ),
            jobOpportunity(
                id = "job_4",
                title = "Ingénieur Cybersécurité & Auditeur SOC",
                company = "DXC Technology",
                companyLogoUrl = "",
                location = "Casablanca (Shorex)",
                contractType = ContractType.CDI.label,
                category = JobCategory.RESEAUX.label,
                postedAt = com.google.firebase.Timestamp(now.seconds - oneDay * 4, 0),
                description = "Surveillance, détection et réponse aux incidents de sécurité sur notre Security Operations Center. Analyse des vulnérabilités et audits de conformité.",
                requirements = listOf(
                    "Diplôme d'ingénieur d'État EMSI en Réseaux & Sécurité",
                    "Connaissance des protocoles réseau et outils SIEM (Splunk, QRadar)",
                    "Certifications type CEH ou Security+ appréciées"
                ),
                skills = listOf("Cybersecurity", "SIEM", "Pentesting", "Network Security", "Linux"),
                salary = "Selon profil + Avantages groupe",
                isFeatured = true,
                isBookmarked = localBookmarks["job_4"] ?: false,
                isApplied = localApplications["job_4"] ?: false
            ),
            jobOpportunity(
                id = "job_5",
                title = "Stagiaire Développeur Full-Stack Java / React",
                company = "Oracle Morocco R&D",
                companyLogoUrl = "",
                location = "Casablanca (Casa Anfa)",
                contractType = ContractType.STAGE_TECHNIQUE.label,
                category = JobCategory.INFORMATIQUE.label,
                postedAt = com.google.firebase.Timestamp(now.seconds - oneDay * 5, 0),
                description = "Participation au développement d'applications web d'entreprise avec Spring Boot en backend et React/TypeScript en frontend.",
                requirements = listOf(
                    "Étudiant EMSI 3ème ou 4ème année",
                    "Bases solides en Java/Spring Boot et JavaScript/TypeScript",
                    "Bases de données relationnelles PostgreSQL/MySQL"
                ),
                skills = listOf("Java", "Spring Boot", "React", "TypeScript", "PostgreSQL"),
                salary = "Stage rémunéré",
                isFeatured = false,
                isBookmarked = localBookmarks["job_5"] ?: false,
                isApplied = localApplications["job_5"] ?: false
            ),
            jobOpportunity(
                id = "job_6",
                title = "Ingénieur Structure & BTP - Bureau d'Études",
                company = "Novec (Groupe CDG)",
                companyLogoUrl = "",
                location = "Rabat",
                contractType = ContractType.STAGE_PFE.label,
                category = JobCategory.GENIE_CIVIL.label,
                postedAt = com.google.firebase.Timestamp(now.seconds - oneDay * 6, 0),
                description = "Dimensionnement de structures en béton armé et charpente métallique pour des projets d'infrastructure d'envergure nationale.",
                requirements = listOf(
                    "Étudiant EMSI Génie Civil 5ème année",
                    "Maîtrise d'AutoCAD, Robot Structural Analysis, CBS",
                    "Rigueur et respect des normes BAEL/Eurocodes"
                ),
                skills = listOf("Génie Civil", "Béton Armé", "AutoCAD", "Robot Structural", "BIM"),
                salary = "Gratification de stage",
                isFeatured = false,
                isBookmarked = localBookmarks["job_6"] ?: false,
                isApplied = localApplications["job_6"] ?: false
            )
        )
    }
}
