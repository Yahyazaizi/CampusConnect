package com.campusconnect.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.ApiResult
import com.campusconnect.app.data.NewsItem
import com.campusconnect.app.data.NewsRepository
import com.campusconnect.app.data.CampusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CampusViewModel(private val repo: CampusRepository = CampusRepository()) : ViewModel() {

    private fun <T> Flow<List<T>>.state(): StateFlow<List<T>> =
        catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val announcements = repo.announcements().state()
    val schedule = repo.schedule().state()
    val rides = repo.rides().state()

    /** Actualités récupérées via l'API REST (vide tant que l'URL du backend n'est pas configurée). */
    var news by mutableStateOf<List<NewsItem>>(emptyList())
        private set

    /** Message d'erreur affichable ; null si tout va bien OU si l'intégration n'est pas configurée (cas normal). */
    var newsError by mutableStateOf<String?>(null)
        private set

    private val newsRepo = NewsRepository()

    init {
        loadNews()
    }

    fun loadNews() {
        viewModelScope.launch {
            when (val r = newsRepo.load()) {
                is ApiResult.Success -> { news = r.value.items; newsError = null }
                is ApiResult.Failure -> {
                    newsError = if (r.error.kind == com.campusconnect.app.data.ApiErrorKind.NOT_CONFIGURED) null else r.error.message
                }
            }
        }
    }

    val uid get() = repo.currentUid()

    fun joinRide(id: String) = viewModelScope.launch { runCatching { repo.joinRide(id) } }

    fun createRide(from: String, to: String, departure: String, seats: Int) =
        viewModelScope.launch { runCatching { repo.createRide(from, to, departure, seats) } }
}
