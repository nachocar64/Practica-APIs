package com.example.practicaapis.ui.mlp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.practicaapis.data.MlpFavoritesRepository
import com.example.practicaapis.data.MlpRepository
import com.example.practicaapis.data.defaultMlpRepository
import com.example.practicaapis.model.Pony
import com.example.practicaapis.util.Resultado
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
internal class MlpDetailViewModel(
    private val repository: MlpRepository = defaultMlpRepository,
    private val favoritesRepository: MlpFavoritesRepository? = defaultMlpFavoritesRepository(),
    private val customScope: CoroutineScope? = null
) : ViewModel() {
    private val scope: CoroutineScope
        get() = customScope ?: viewModelScope

    private data class RequestState(
        val id: Int? = null,
        val missing: Boolean = false,
        val failed: Boolean = false
    )

    private val requestState = MutableStateFlow(RequestState())
    private val cachedDetail = requestState.map { it.id }.distinctUntilChanged().flatMapLatest { id ->
        if (id == null) flowOf(null to null)
        else repository.observeDetail(id).map { id to it }
    }

    val state: StateFlow<MlpDetailUiState> = combine(
        requestState,
        cachedDetail,
        favoritesRepository?.getFavoriteIds() ?: flowOf(emptySet())
    ) { request, (id, pony), favoriteIds ->
        when {
            request.id == null || request.id != id -> MlpDetailUiState.Loading
            pony != null -> MlpDetailUiState.Ready(pony, pony.id in favoriteIds, request.failed)
            request.failed -> MlpDetailUiState.Error
            request.missing -> MlpDetailUiState.Missing
            else -> MlpDetailUiState.Loading
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), MlpDetailUiState.Loading)

    private var request: Job? = null

    fun load(id: Int, retry: Boolean = false) {
        if (requestState.value.id == id && (!retry || request?.isActive == true)) return
        request?.cancel()
        requestState.value = RequestState(id)
        request = scope.launch {
            val result = repository.loadDetail(id, favoritesRepository?.getFavoriteById(id), retry)
            ensureActive()
            requestState.value = RequestState(
                id,
                missing = result is Resultado.Exito && !result.datos,
                failed = result is Resultado.Error
            )
        }
    }

    fun toggleFavorite(pony: Pony) {
        scope.launch {
            favoritesRepository?.toggleFavorite(pony)
        }
    }

    fun close() {
        request?.cancel()
        requestState.value = RequestState()
    }
}
