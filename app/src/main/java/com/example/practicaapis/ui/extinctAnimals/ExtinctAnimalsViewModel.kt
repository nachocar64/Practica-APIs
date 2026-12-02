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

/**
 * MVVM offline-first: el contenido (destacado, colección y favoritos) llega solo de los Flow de Room.
 * El ViewModel únicamente guarda el estado de red ([DiscoveryStatus]) y lo combina con esos datos.
 */
internal class ExtinctAnimalsViewModel(
    private val repository: ExtinctAnimalsRepository,
    private val favoritesRepository: ExtinctAnimalsFavoritesRepository
) : ViewModel() {
    // Empieza en Loading hasta saber si hay caché, para no mostrar un estado vacío falso.
    private val discoveryStatus = MutableStateFlow(DiscoveryStatus.Loading)

    val state: StateFlow<ExtinctAnimalsUiState> = combine(
        repository.observeFeatured(),
        repository.observeCollection(),
        discoveryStatus,
        favoritesRepository.observeFavorites(),
        favoritesRepository.observeFavoriteIds()
    ) { featured, collection, status, favorites, favoriteIds ->
        ExtinctAnimalsUiState(
            featured = featured,
            collection = collection,
            discoveryStatus = status,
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
        // Cache-first: con un animal guardado no se pide red al abrir; sin datos, se descubre uno.
        viewModelScope.launch {
            if (repository.hasCachedDiscovery()) {
                discoveryStatus.value = DiscoveryStatus.Ready
            } else {
                runDiscovery()
            }
        }
    }

    /** Pide otro animal. Ignora pulsaciones mientras hay una petición en curso. */
    fun discover() {
        val current = discoveryStatus.value
        if (current.inProgress) return
        discoveryStatus.value = if (current == DiscoveryStatus.Error) {
            DiscoveryStatus.Retrying
        } else {
            DiscoveryStatus.Loading
        }
        viewModelScope.launch { runDiscovery() }
    }

    private suspend fun runDiscovery() {
        // El animal nuevo llega a la UI por el Flow de Room; aquí solo se traduce el resultado a estado.
        discoveryStatus.value = when (val result = repository.discover()) {
            is Resultado.Error -> DiscoveryStatus.Error
            is Resultado.Exito -> if (result.datos == null) DiscoveryStatus.Empty else DiscoveryStatus.Ready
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
                    repository = ExtinctAnimalsRepository(cacheDao = database.cacheDao()),
                    favoritesRepository = ExtinctAnimalsFavoritesRepository(database.favoriteDao())
                )
            }
        }
    }
}
