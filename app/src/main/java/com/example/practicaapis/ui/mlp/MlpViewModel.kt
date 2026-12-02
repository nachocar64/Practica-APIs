package com.example.practicaapis.ui.mlp

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.practicaapis.CurioApplication
import com.example.practicaapis.data.MlpFavoritesRepository
import com.example.practicaapis.data.CachedSearch
import com.example.practicaapis.data.MlpRepository
import com.example.practicaapis.data.defaultMlpRepository
import com.example.practicaapis.data.mlpQueryKey
import com.example.practicaapis.data.local.mlp.MlpDatabase
import com.example.practicaapis.model.Pony
import com.example.practicaapis.util.Resultado
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun defaultMlpFavoritesRepository(): MlpFavoritesRepository? =
    runCatching { CurioApplication.instance }.getOrNull()?.let { app ->
        MlpFavoritesRepository(MlpDatabase.getInstance(app).mlpFavoriteDao())
    }

@OptIn(ExperimentalCoroutinesApi::class)
internal class MlpViewModel(
    private val repository: MlpRepository = defaultMlpRepository,
    private val favoritesRepository: MlpFavoritesRepository? = defaultMlpFavoritesRepository(),
    private val customScope: CoroutineScope? = null,
    private val savedState: SavedStateHandle = SavedStateHandle()
) : ViewModel() {
    constructor(savedStateHandle: SavedStateHandle) : this(
        repository = defaultMlpRepository,
        savedState = savedStateHandle
    )

    private val scope: CoroutineScope
        get() = customScope ?: viewModelScope

    private val restoredState = MlpUiState(
        query = savedState.get<String>(QUERY_KEY).orEmpty(),
        showingFavorites = savedState.get<Boolean>(FAVORITES_KEY) ?: false
    )
    private val baseState = MutableStateFlow(restoredState)

    private val searchResults = baseState.map { mlpQueryKey(it.query) }
        .distinctUntilChanged()
        .flatMapLatest { key ->
            if (key.isEmpty()) flowOf(key to CachedSearch(emptyList(), false))
            else repository.observeSearch(key).map { key to it }
        }

    val state: StateFlow<MlpUiState> = combine(
        baseState,
        repository.observeCatalog(),
        searchResults,
        favoritesRepository?.getFavorites() ?: flowOf(emptyList())
    ) { base, (catalog, cursor), (key, results), favorites ->
        val search = results.takeIf { key == mlpQueryKey(base.query) }
        base.copy(
            catalog = catalog,
            hasMore = cursor?.hasMore == true,
            loadingCatalog = base.loadingCatalog && cursor == null,
            searchResults = search?.ponies.orEmpty(),
            searchIsPartial = search?.isPartial == true,
            favoriteIds = favorites.mapTo(mutableSetOf(), Pony::id),
            favorites = favorites
        )
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), restoredState)

    private var pageJob: Job? = null
    private var searchJob: Job? = null

    init {
        loadCatalog(onlyIfMissing = true)
        if (restoredState.isSearching) search(debounce = false)
    }

    fun loadMore() = loadCatalog(onlyIfMissing = false)

    private fun loadCatalog(onlyIfMissing: Boolean) {
        if (pageJob?.isActive == true) return
        val initial = onlyIfMissing || baseState.value.catalogError
        baseState.update {
            it.copy(
                loadingCatalog = initial,
                loadingMore = !initial,
                catalogError = false,
                pageError = false
            )
        }
        pageJob = scope.launch {
            val result = repository.loadCatalogPage(PAGE_SIZE, onlyIfMissing)
            ensureActive()
            baseState.update {
                val failed = result is Resultado.Error
                it.copy(
                    catalogError = initial && failed,
                    pageError = !initial && failed,
                    loadingCatalog = false,
                    loadingMore = false
                )
            }
        }
    }

    fun changeQuery(query: String) {
        savedState[QUERY_KEY] = query
        val changed = mlpQueryKey(query) != mlpQueryKey(baseState.value.query)
        baseState.update {
            if (changed) it.copy(query = query, searchError = false, loadingSearch = query.isNotBlank())
            else it.copy(query = query)
        }
        if (changed) search(debounce = true)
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
        savedState[FAVORITES_KEY] = show
        baseState.update { it.copy(showingFavorites = show) }
    }

    fun toggleShowingFavorites() {
        showFavorites(!baseState.value.showingFavorites)
    }

    private fun search(debounce: Boolean) {
        searchJob?.cancel()
        val query = baseState.value.query.trim()
        if (query.isEmpty()) return
        baseState.update { it.copy(searchError = false, loadingSearch = true) }
        searchJob = scope.launch {
            if (debounce) delay(350)
            val result = repository.search(query)
            ensureActive()
            baseState.update { it.copy(searchError = result is Resultado.Error, loadingSearch = false) }
        }
    }

    private companion object {
        const val PAGE_SIZE = 20
        const val QUERY_KEY = "mlpQuery"
        const val FAVORITES_KEY = "mlpShowingFavorites"
    }
}
