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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CampusViewModel(
    private val repo: CampusRepository = CampusRepository()
) : ViewModel() {

    private fun <T> Flow<List<T>>.state(): StateFlow<List<T>> =
        catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val announcements = repo.announcements().state()
    val schedule = repo.schedule().state()
    val rides = repo.rides().state()

    var rideMessage by mutableStateOf<String?>(null)
        private set

    var news by mutableStateOf<List<NewsItem>>(emptyList())
        private set

    var newsError by mutableStateOf<String?>(null)
        private set

    private val newsRepo = NewsRepository()

    init {
        loadNews()
    }

    fun loadNews() {
        viewModelScope.launch {
            when (val r = withContext(Dispatchers.IO) { newsRepo.load() }) {   // appel réseau bloquant (Java) : hors thread principal
                is ApiResult.Success -> {
                    news = r.value.items
                    newsError = null
                }
                is ApiResult.Failure -> {
                    newsError =
                        if (r.error.kind == com.campusconnect.app.data.ApiErrorKind.NOT_CONFIGURED)
                            null else r.error.message
                }
            }
        }
    }

    val uid get() = repo.currentUid()

    fun joinRide(id: String) {
        viewModelScope.launch {
            rideMessage = "Envoi de la demande..."
            runCatching { repo.joinRide(id) }
                .onSuccess { rideMessage = "Demande envoyée au conducteur." }
                .onFailure {
                    rideMessage = it.message ?: "Impossible d'envoyer la demande."
                }
        }
    }

    fun createRide(from: String, to: String, departureAtMillis: Long, seats: Int) {
        viewModelScope.launch {
            rideMessage = "Publication en cours..."
            runCatching { repo.createRide(from, to, departureAtMillis, seats) }
                .onSuccess { rideMessage = "Trajet publié." }
                .onFailure {
                    rideMessage = it.message ?: "Impossible de publier le trajet."
                }
        }
    }

    fun clearRideMessage() {
        rideMessage = null
    }
}
