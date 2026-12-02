package com.example.practicaapis.ui.mlp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.practicaapis.CurioApplication
import com.example.practicaapis.data.MlpFavoritesRepository
import com.example.practicaapis.data.MlpRepository
import com.example.practicaapis.data.local.mlp.MlpDatabase
import com.example.practicaapis.model.Pony
import com.example.practicaapis.util.Resultado
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun defaultMlpFavoritesRepository(): MlpFavoritesRepository? =
    runCatching { CurioApplication.instance }.getOrNull()?.let { app ->
        MlpFavoritesRepository(MlpDatabase.getInstance(app).mlpFavoriteDao())
    }

internal class MlpViewModel(
    private val repository: MlpRepository = MlpRepository(),
    private val favoritesRepository: MlpFavoritesRepository? = defaultMlpFavoritesRepository(),
    private val customScope: CoroutineScope? = null
) : ViewModel() {
    private val scope: CoroutineScope
        get() = customScope ?: viewModelScope

    private val baseState = MutableStateFlow(MlpUiState())

    val state: StateFlow<MlpUiState> = combine(
        baseState,
        favoritesRepository?.getFavoriteIds() ?: flowOf(emptySet()),
        favoritesRepository?.getFavorites() ?: flowOf(emptyList())
    ) { base, favoriteIds, favorites ->
        base.copy(
            favoriteIds = favoriteIds,
            favorites = favorites
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MlpUiState()
    )

    private var offset = 0
    private var pageJob: Job? = null
    private var searchJob: Job? = null

    init {
        loadMore()
    }

    fun loadMore() {
        if (pageJob?.isActive == true || !baseState.value.hasMore) return
        val initial = offset == 0
        baseState.update {
            it.copy(
                loadingCatalog = initial,
                loadingMore = !initial,
                catalogError = false,
                pageError = false
            )
        }
        pageJob = scope.launch {
            val result = repository.catalog(PAGE_SIZE, offset)
            ensureActive()
            when (result) {
                is Resultado.Exito -> {
                    val page = result.datos
                    offset += page.receivedCount
                    baseState.update {
                        it.copy(
                            catalog = (it.catalog + page.ponies).distinctBy(Pony::id),
                            hasMore = page.receivedCount >= PAGE_SIZE,
                            loadingCatalog = false,
                            loadingMore = false
                        )
                    }
                }
                is Resultado.Error -> baseState.update {
                    it.copy(
                        catalogError = initial,
                        pageError = !initial,
                        loadingCatalog = false,
                        loadingMore = false
                    )
                }
            }
        }
    }

    fun changeQuery(query: String) {
        val previous = baseState.value.query.trim()
        baseState.update { it.copy(query = query) }
        if (query.trim() != previous) search(debounce = true)
    }

    fun retry() {
        if (baseState.value.isSearching) search(debounce = false) else loadMore()
    }

    fun toggleFavorite(pony: Pony) {
        scope.launch {
            favoritesRepository?.toggleFavorite(pony)
        }
    }

    fun removeFavorite(id: Int) {
        scope.launch {
            favoritesRepository?.removeFavorite(id)
        }
    }

    fun showFavorites(show: Boolean) {
        baseState.update { it.copy(showingFavorites = show) }
    }

    fun toggleShowingFavorites() {
        baseState.update { it.copy(showingFavorites = !it.showingFavorites) }
    }

    private fun search(debounce: Boolean) {
        searchJob?.cancel()
        val query = baseState.value.query.trim()
        baseState.update {
            it.copy(searchResults = emptyList(), searchError = false, loadingSearch = query.isNotEmpty())
        }
        if (query.isEmpty()) return
        searchJob = scope.launch {
            if (debounce) delay(350)
            val result = repository.search(query)
            ensureActive()
            baseState.update {
                when (result) {
                    is Resultado.Exito -> it.copy(searchResults = result.datos.ponies, loadingSearch = false)
                    is Resultado.Error -> it.copy(searchError = true, loadingSearch = false)
                }
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
