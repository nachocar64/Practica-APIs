package com.example.practicaapis.ui.jokes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.practicaapis.CurioApplication
import com.example.practicaapis.data.JokesFavoritesRepository
import com.example.practicaapis.data.JokesRepository
import com.example.practicaapis.data.local.jokes.JokesDatabase
import com.example.practicaapis.model.Joke
import com.example.practicaapis.model.JokeCategory
import com.example.practicaapis.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class BaseJokesUiState(
    val joke: Joke? = null,
    val category: JokeCategory = JokeCategory.ALL,
    val isLoading: Boolean = false,
    val isRetrying: Boolean = false,
    val errorMessage: String? = null,
    val isPunchlineVisible: Boolean = false,
)

data class JokesUiState(
    val joke: Joke? = null,
    val category: JokeCategory = JokeCategory.ALL,
    val isLoading: Boolean = false,
    val isRetrying: Boolean = false,
    val errorMessage: String? = null,
    val isPunchlineVisible: Boolean = false,
    val favoriteIds: Set<Int> = emptySet(),
    val favoritesList: List<Joke> = emptyList(),
    val showingFavorites: Boolean = false,
)

class JokesViewModel(
    private val repository: JokesRepository = JokesRepository(),
    private val favoritesRepository: JokesFavoritesRepository? = if (runCatching { CurioApplication.instance }.isSuccess) {
        JokesFavoritesRepository(JokesDatabase.getInstance(CurioApplication.instance).jokesFavoriteDao())
    } else {
        null
    },
) : ViewModel() {

    private val _baseUiState = MutableStateFlow(BaseJokesUiState(isLoading = true))
    private val _showingFavorites = MutableStateFlow(false)

    val uiState: StateFlow<JokesUiState> = combine(
        _baseUiState,
        _showingFavorites,
        favoritesRepository?.getFavoriteIds() ?: flowOf(emptySet()),
        favoritesRepository?.getFavorites() ?: flowOf(emptyList())
    ) { base, showingFavorites, favIds, favList ->
        JokesUiState(
            joke = base.joke,
            category = base.category,
            isLoading = base.isLoading,
            isRetrying = base.isRetrying,
            errorMessage = base.errorMessage,
            isPunchlineVisible = base.isPunchlineVisible,
            favoriteIds = favIds,
            favoritesList = favList,
            showingFavorites = showingFavorites
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = JokesUiState(isLoading = true)
    )

    private var requestJob: Job? = null

    init {
        loadJoke()
    }

    fun selectCategory(category: JokeCategory) {
        if (_baseUiState.value.category == category && (_baseUiState.value.joke != null) && (_baseUiState.value.errorMessage == null)) {
            return
        }
        loadJoke(category)
    }

    fun fetchAnotherJoke() {
        loadJoke(_baseUiState.value.category)
    }

    fun retry() {
        loadJoke(_baseUiState.value.category, isRetry = true)
    }

    fun resetCategories() {
        loadJoke(JokeCategory.ALL)
    }

    fun showPunchline() {
        _baseUiState.update { it.copy(isPunchlineVisible = true) }
    }

    fun toggleFavorite(joke: Joke) {
        viewModelScope.launch {
            favoritesRepository?.toggleFavorite(joke)
        }
    }

    fun removeFavorite(id: Int) {
        viewModelScope.launch {
            favoritesRepository?.removeFavorite(id)
        }
    }

    fun showFavorites(show: Boolean) {
        _showingFavorites.value = show
    }

    fun toggleShowingFavorites() {
        _showingFavorites.update { !it }
    }

    private fun loadJoke(category: JokeCategory = _baseUiState.value.category, isRetry: Boolean = false) {
        if (requestJob?.isActive == true) return
        requestJob = viewModelScope.launch {
            _baseUiState.update { current ->
                current.copy(
                    category = category,
                    isLoading = true,
                    isRetrying = isRetry,
                    errorMessage = null,
                    isPunchlineVisible = false
                )
            }
            try {
                when (val result = repository.getJoke(category)) {
                    is Resultado.Exito -> {
                        _baseUiState.update { current ->
                            current.copy(
                                joke = result.datos,
                                isLoading = false,
                                isRetrying = false,
                                errorMessage = null,
                                isPunchlineVisible = false
                            )
                        }
                    }
                    is Resultado.Error -> {
                        _baseUiState.update { current ->
                            current.copy(
                                isLoading = false,
                                isRetrying = false,
                                errorMessage = result.mensaje
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }
}
