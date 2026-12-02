package com.example.practicaapis.ui.mlp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.practicaapis.data.MlpFavoritesRepository
import com.example.practicaapis.data.MlpRepository
import com.example.practicaapis.model.Pony
import com.example.practicaapis.util.Resultado
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class MlpDetailViewModel(
    private val repository: MlpRepository = MlpRepository(),
    private val favoritesRepository: MlpFavoritesRepository? = defaultMlpFavoritesRepository(),
    private val customScope: CoroutineScope? = null
) : ViewModel() {
    private val scope: CoroutineScope
        get() = customScope ?: viewModelScope

    private val baseState = MutableStateFlow<MlpDetailUiState>(MlpDetailUiState.Loading)

    val state: StateFlow<MlpDetailUiState> = combine(
        baseState,
        favoritesRepository?.getFavoriteIds() ?: flowOf(emptySet())
    ) { detail, favoriteIds ->
        when (detail) {
            is MlpDetailUiState.Ready -> detail.copy(isFavorite = detail.pony.id in favoriteIds)
            else -> detail
        }
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MlpDetailUiState.Loading
    )

    private var selectedId: Int? = null
    private var request: Job? = null

    fun load(id: Int, retry: Boolean = false) {
        if (selectedId == id && (!retry || request?.isActive == true)) return
        request?.cancel()
        selectedId = id
        baseState.value = MlpDetailUiState.Loading
        request = scope.launch {
            val result = repository.detail(id)
            ensureActive()
            baseState.value = when (result) {
                is Resultado.Exito -> {
                    val pony = result.datos ?: favoritesRepository?.getFavoriteById(id)
                    pony?.let { MlpDetailUiState.Ready(it) } ?: MlpDetailUiState.Missing
                }
                is Resultado.Error -> {
                    favoritesRepository?.getFavoriteById(id)?.let { MlpDetailUiState.Ready(it) }
                        ?: MlpDetailUiState.Error
                }
            }
        }
    }

    fun toggleFavorite(pony: Pony) {
        scope.launch {
            favoritesRepository?.toggleFavorite(pony)
        }
    }

    fun close() {
        request?.cancel()
        selectedId = null
        baseState.value = MlpDetailUiState.Loading
    }
}
