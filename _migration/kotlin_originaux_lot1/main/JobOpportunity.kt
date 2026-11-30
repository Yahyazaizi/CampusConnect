package com.campusconnect.app.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

/**
 * Offre d'emploi ou de stage pour les étudiants EMSI (collection jobs).
 */
data class JobOpportunity(
    @DocumentId val id: String = "",
    val title: String = "",
    val company: String = "",
    val companyLogoUrl: String = "",
    val location: String = "",
    val contractType: String = ContractType.STAGE_PFE.label, // Stage PFE, Stage Technique, CDI, CDD
    val category: String = JobCategory.INFORMATIQUE.label,
    val postedAt: Timestamp = Timestamp.now(),
    val description: String = "",
    val requirements: List<String> = emptyList(),
    val skills: List<String> = emptyList(),
    val salary: String = "",
    val isFeatured: Boolean = false,
    val isBookmarked: Boolean = false,
    val isApplied: Boolean = false
)

enum class ContractType(val label: String) {
    STAGE_PFE("Stage PFE"),
    STAGE_TECHNIQUE("Stage Technique"),
    CDI("CDI"),
    CDD("CDD"),
    FREELANCE("Freelance")
}

enum class JobCategory(val label: String) {
    ALL("Toutes"),
    INFORMATIQUE("Informatique & Dev"),
    IA_DATA("IA & Big Data"),
    RESEAUX("Réseaux & Cyber"),
    GENIE_CIVIL("Génie Civil"),
    FINANCE("Finance & Gestion")
}
