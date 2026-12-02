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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class MainJokeState(
    val joke: Joke? = null,
    val category: JokeCategory = JokeCategory.ALL,
    val isLoading: Boolean = false,
    val isRetrying: Boolean = false,
    val errorMessage: String? = null,
    val isPunchlineVisible: Boolean = false,
    val showingFavorites: Boolean = false,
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
    private val repository: JokesRepository = if (runCatching { CurioApplication.instance }.isSuccess) {
        JokesRepository(cacheDao = JokesDatabase.getInstance(CurioApplication.instance).jokesCacheDao())
    } else {
        JokesRepository()
    },
    private val favoritesRepository: JokesFavoritesRepository? = if (runCatching { CurioApplication.instance }.isSuccess) {
        JokesFavoritesRepository(JokesDatabase.getInstance(CurioApplication.instance).jokesFavoriteDao())
    } else {
        null
    },
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow(JokeCategory.ALL)
    private val _isLoading = MutableStateFlow(true)
    private val _isRetrying = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _isPunchlineVisible = MutableStateFlow(false)
    private val _showingFavorites = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val _cachedJoke: Flow<Joke?> = _selectedCategory.flatMapLatest { category ->
        repository.observeJokeForCategory(category)
    }

    private val _mainJokeState: Flow<MainJokeState> = combine(
        _selectedCategory,
        _cachedJoke,
        _isLoading,
        _isRetrying,
        _errorMessage
    ) { category, joke, isLoading, isRetrying, errorMessage ->
        MainJokeState(
            joke = joke,
            category = category,
            isLoading = isLoading,
            isRetrying = isRetrying,
            errorMessage = errorMessage
        )
    }.combine(_isPunchlineVisible) { main, isPunchlineVisible ->
        main.copy(isPunchlineVisible = isPunchlineVisible)
    }.combine(_showingFavorites) { main, showingFavorites ->
        main.copy(showingFavorites = showingFavorites)
    }

    val uiState: StateFlow<JokesUiState> = combine(
        _mainJokeState,
        favoritesRepository?.getFavoriteIds() ?: flowOf(emptySet()),
        favoritesRepository?.getFavorites() ?: flowOf(emptyList())
    ) { main, favIds, favList ->
        JokesUiState(
            joke = main.joke,
            category = main.category,
            isLoading = main.isLoading,
            isRetrying = main.isRetrying,
            errorMessage = main.errorMessage,
            isPunchlineVisible = main.isPunchlineVisible,
            favoriteIds = favIds,
            favoritesList = favList,
            showingFavorites = main.showingFavorites
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = JokesUiState(isLoading = true)
    )

    private var requestJob: Job? = null

    init {
        loadJokeInitial()
    }

    private fun loadJokeInitial() {
        requestJob?.cancel()
        requestJob = viewModelScope.launch {
            val category = _selectedCategory.value
            val cached = repository.observeJokeForCategory(category).first()
            if (cached == null) {
                fetchJokeInternal(category, isRetry = false)
            } else {
                _isLoading.value = false
                _errorMessage.value = null
            }
        }
    }

    fun selectCategory(category: JokeCategory) {
        if (_selectedCategory.value == category && uiState.value.joke != null && _errorMessage.value == null) {
            return
        }
        _selectedCategory.value = category
        _isPunchlineVisible.value = false
        _errorMessage.value = null

        requestJob?.cancel()
        requestJob = viewModelScope.launch {
            val cached = repository.observeJokeForCategory(category).first()
            if (cached == null) {
                fetchJokeInternal(category, isRetry = false)
            } else {
                _isLoading.value = false
            }
        }
    }

    fun fetchAnotherJoke() {
        requestJob?.cancel()
        requestJob = viewModelScope.launch {
            fetchJokeInternal(_selectedCategory.value, isRetry = false)
        }
    }

    fun retry() {
        requestJob?.cancel()
        requestJob = viewModelScope.launch {
            fetchJokeInternal(_selectedCategory.value, isRetry = true)
        }
    }

    fun resetCategories() {
        selectCategory(JokeCategory.ALL)
    }

    fun showPunchline() {
        _isPunchlineVisible.value = true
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

    private suspend fun fetchJokeInternal(category: JokeCategory, isRetry: Boolean) {
        _isLoading.value = true
        _isRetrying.value = isRetry
        _errorMessage.value = null
        _isPunchlineVisible.value = false

        try {
            when (val result = repository.fetchAndCacheJoke(category)) {
                is Resultado.Exito -> {
                    _isLoading.value = false
                    _isRetrying.value = false
                    _errorMessage.value = null
                }
                is Resultado.Error -> {
                    _isLoading.value = false
                    _isRetrying.value = false
                    _errorMessage.value = result.mensaje
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _isLoading.value = false
            _isRetrying.value = false
            _errorMessage.value = e.message ?: "Couldn't load joke. Try again."
        }
    }
}
