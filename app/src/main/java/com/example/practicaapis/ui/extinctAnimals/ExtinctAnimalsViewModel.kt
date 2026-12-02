package com.example.practicaapis.ui.extinctAnimals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.practicaapis.data.ExtinctAnimalsFavoritesRepository
import com.example.practicaapis.data.ExtinctAnimalsRepository
import com.example.practicaapis.data.local.extinctAnimals.ExtinctAnimalsDatabase
import com.example.practicaapis.model.ExtinctAnimal
import com.example.practicaapis.util.Resultado
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class DiscoveryStatus {
    Loading, Retrying, Ready, Empty, Error;

    val inProgress: Boolean get() = this == Loading || this == Retrying
}

internal data class ExtinctAnimalsUiState(
    val featured: ExtinctAnimal? = null,
    val collection: List<ExtinctAnimal> = emptyList(),
    val discoveryStatus: DiscoveryStatus = DiscoveryStatus.Ready,
    val favorites: List<ExtinctAnimal> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    /** `false` hasta que Room emite por primera vez; evita cerrar un detalle restaurado. */
    val isLocalDataLoaded: Boolean = false
) {
    fun isFavorite(animal: ExtinctAnimal): Boolean = animal.id in favoriteIds

    fun findAnimal(id: String): ExtinctAnimal? =
        collection.firstOrNull { it.id == id } ?: favorites.firstOrNull { it.id == id }
}

private data class SessionState(
    val featured: ExtinctAnimal? = null,
    val collection: List<ExtinctAnimal> = emptyList(),
    val discoveryStatus: DiscoveryStatus = DiscoveryStatus.Ready
)

internal class ExtinctAnimalsViewModel(
    private val repository: ExtinctAnimalsRepository,
    private val favoritesRepository: ExtinctAnimalsFavoritesRepository
) : ViewModel() {
    private val session = MutableStateFlow(SessionState())

    val state: StateFlow<ExtinctAnimalsUiState> = combine(
        session,
        favoritesRepository.observeFavorites(),
        favoritesRepository.observeFavoriteIds()
    ) { current, favorites, favoriteIds ->
        ExtinctAnimalsUiState(
            featured = current.featured,
            collection = current.collection,
            discoveryStatus = current.discoveryStatus,
            favorites = favorites,
            favoriteIds = favoriteIds,
            isLocalDataLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExtinctAnimalsUiState(discoveryStatus = DiscoveryStatus.Loading)
    )

    init {
        discover()
    }

    fun discover() {
        val current = session.value
        if (current.discoveryStatus.inProgress) return
        val status = if (current.discoveryStatus == DiscoveryStatus.Error) {
            DiscoveryStatus.Retrying
        } else {
            DiscoveryStatus.Loading
        }
        session.value = current.copy(discoveryStatus = status)

        viewModelScope.launch {
            val result = repository.discover()
            session.update { previous ->
                when (result) {
                    is Resultado.Error -> previous.copy(discoveryStatus = DiscoveryStatus.Error)
                    is Resultado.Exito -> {
                        val animal = result.datos
                        if (animal == null) {
                            previous.copy(discoveryStatus = DiscoveryStatus.Empty)
                        } else {
                            previous.copy(
                                featured = animal,
                                collection = (previous.collection + animal).distinctBy(ExtinctAnimal::id),
                                discoveryStatus = DiscoveryStatus.Ready
                            )
                        }
                    }
                }
            }
        }
    }

    fun toggleFavorite(animal: ExtinctAnimal) {
        viewModelScope.launch { favoritesRepository.toggleFavorite(animal) }
    }

    fun removeFavorite(id: String) {
        viewModelScope.launch { favoritesRepository.removeFavorite(id) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                val database = ExtinctAnimalsDatabase.getInstance(application)
                ExtinctAnimalsViewModel(
                    repository = ExtinctAnimalsRepository(),
                    favoritesRepository = ExtinctAnimalsFavoritesRepository(database.favoriteDao())
                )
            }
        }
    }
}
