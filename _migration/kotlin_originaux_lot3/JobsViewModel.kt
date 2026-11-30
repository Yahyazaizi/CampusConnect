package com.campusconnect.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.ContractType
import com.campusconnect.app.data.JobCategory
import com.campusconnect.app.data.JobOpportunity
import com.campusconnect.app.data.JobsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class JobsViewModel(private val repository: JobsRepository = JobsRepository()) : ViewModel() {

    var searchQuery by mutableStateOf("")
        private set
    var selectedCategory by mutableStateOf(JobCategory.ALL.label)
        private set
    var selectedContractType by mutableStateOf<String?>(null)
        private set
    var bookmarksOnly by mutableStateOf(false)
        private set
    var isApplying by mutableStateOf(false)
        private set
    var applicationSuccessMessage by mutableStateOf<String?>(null)
        private set

    val jobs: StateFlow<List<JobOpportunity>> = repository.jobs()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onSearchQueryChange(query: String) {
        searchQuery = query
    }

    fun onCategorySelect(category: String) {
        selectedCategory = category
    }

    fun onContractTypeSelect(contractType: String?) {
        selectedContractType = if (selectedContractType == contractType) null else contractType
    }

    fun toggleBookmarksOnly() {
        bookmarksOnly = !bookmarksOnly
    }

    fun toggleBookmark(jobId: String) {
        repository.toggleBookmark(jobId)
    }

    fun applyToJob(jobId: String, note: String = "", onDone: () -> Unit = {}) {
        isApplying = true
        viewModelScope.launch {
            try {
                repository.applyJob(jobId, note)
                applicationSuccessMessage = "Votre candidature a été transmise avec succès !"
                onDone()
            } finally {
                isApplying = false
            }
        }
    }

    fun dismissSuccessMessage() {
        applicationSuccessMessage = null
    }

    fun setSuccessMessage(msg: String?) {
        applicationSuccessMessage = msg
    }

    fun filterJobs(rawList: List<JobOpportunity>): List<JobOpportunity> {
        return rawList.filter { job ->
            val matchQuery = searchQuery.isBlank() ||
                job.title.contains(searchQuery, ignoreCase = true) ||
                job.company.contains(searchQuery, ignoreCase = true) ||
                job.location.contains(searchQuery, ignoreCase = true) ||
                job.skills.any { it.contains(searchQuery, ignoreCase = true) }

            val matchCategory = selectedCategory == JobCategory.ALL.label ||
                job.category.equals(selectedCategory, ignoreCase = true)

            val matchContract = selectedContractType == null ||
                job.contractType.equals(selectedContractType, ignoreCase = true)

            val matchBookmark = !bookmarksOnly || job.isBookmarked

            matchQuery && matchCategory && matchContract && matchBookmark
        }
    }
}
