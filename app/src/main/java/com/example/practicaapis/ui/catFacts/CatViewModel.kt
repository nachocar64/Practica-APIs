package com.example.practicaapis.ui.catFacts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.practicaapis.data.CatFavoritesRepository
import com.example.practicaapis.data.CatRepository
import com.example.practicaapis.data.local.catFacts.CatDatabase
import com.example.practicaapis.model.CatBreed
import com.example.practicaapis.util.Resultado
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class CatViewModel(
    private val repository: CatRepository,
    private val favoritesRepository: CatFavoritesRepository,
    private val savedState: SavedStateHandle = SavedStateHandle()
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        CatUiState(
            query = savedState.get<String>(QUERY_KEY).orEmpty(),
            filter = savedState.get<String>(FILTER_KEY)?.let { runCatching { CoatFilter.valueOf(it) }.getOrNull() }
                ?: CoatFilter.All,
            showingFavorites = savedState[FAVORITES_KEY] ?: false
        )
    )

    val state: StateFlow<CatUiState> = combine(
        mutableState,
        repository.observeCatalog(),
        favoritesRepository.observeFavorites(),
        favoritesRepository.observeFavoriteKeys()
    ) { current, catalog, favorites, keys ->
        current.copy(
            catalog = catalog,
            favorites = favorites,
            favoriteKeys = keys,
            localDataLoaded = true
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), mutableState.value)

    private var request: Job? = null

    init {
        request = viewModelScope.launch {
            if (repository.isCatalogSynced()) {
                mutableState.update { it.copy(loading = false) }
            } else {
                synchronize()
            }
        }
    }

    fun reload() {
        if (request?.isActive == true) return
        val hasCatalog = state.value.catalog.isNotEmpty()
        mutableState.update {
            it.copy(loading = !hasCatalog, refreshing = hasCatalog, error = false)
        }
        request = viewModelScope.launch { synchronize() }
    }

    private suspend fun synchronize() {
        val result = repository.getCatalog()
        currentCoroutineContext().ensureActive()
        mutableState.update {
            it.copy(
                loading = false,
                refreshing = false,
                error = result is Resultado.Error
            )
        }
    }

    fun changeQuery(query: String) {
        savedState[QUERY_KEY] = query
        mutableState.update { it.copy(query = query) }
    }

    fun selectFilter(filter: CoatFilter) {
        savedState[FILTER_KEY] = filter.name
        mutableState.update { it.copy(filter = filter) }
    }

    fun clearSearch() {
        savedState[QUERY_KEY] = ""
        savedState[FILTER_KEY] = CoatFilter.All.name
        mutableState.update { it.copy(query = "", filter = CoatFilter.All) }
    }

    fun toggleFavorite(breed: CatBreed) {
        viewModelScope.launch { favoritesRepository.toggleFavorite(breed) }
    }

    fun showFavorites(show: Boolean) {
        savedState[FAVORITES_KEY] = show
        mutableState.update { it.copy(showingFavorites = show) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                val database = CatDatabase.getInstance(application)
                CatViewModel(
                    CatRepository(database.cacheDao()),
                    CatFavoritesRepository(database.favoriteDao()),
                    createSavedStateHandle()
                )
            }
        }

        private const val QUERY_KEY = "catQuery"
        private const val FILTER_KEY = "catFilter"
        private const val FAVORITES_KEY = "catShowingFavorites"
    }
}
