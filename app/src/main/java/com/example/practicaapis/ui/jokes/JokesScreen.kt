package com.example.practicaapis.ui.jokes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.practicaapis.R
import com.example.practicaapis.model.Joke
import com.example.practicaapis.model.JokeCategory
import com.example.practicaapis.ui.components.CurioIcon
import com.example.practicaapis.ui.components.CurioSymbol
import com.example.practicaapis.ui.components.EmptyContent
import com.example.practicaapis.ui.components.ErrorContent
import com.example.practicaapis.ui.components.LoadingContent
import com.example.practicaapis.ui.jokes.components.JokeCard
import com.example.practicaapis.ui.jokes.components.JokeCategorySelector
import com.example.practicaapis.ui.theme.PracticaAPIsTheme

@Composable
fun JokesScreen(
    modifier: Modifier = Modifier,
    onDetailOpenChanged: (Boolean) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onToggleTheme: () -> Unit = {},
) {
    val viewModel: JokesViewModel = viewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(onDetailOpenChanged) {
        onDetailOpenChanged(false)
    }

    BackHandler(enabled = state.showingFavorites) {
        viewModel.showFavorites(false)
    }

    JokesContent(
        state = state,
        onCategorySelected = viewModel::selectCategory,
        onAnotherJoke = viewModel::fetchAnotherJoke,
        onShowPunchline = viewModel::showPunchline,
        onRetry = viewModel::retry,
        onResetCategories = viewModel::resetCategories,
        onToggleFavorite = viewModel::toggleFavorite,
        onRemoveFavorite = viewModel::removeFavorite,
        onToggleFavoritesView = viewModel::toggleShowingFavorites,
        modifier = modifier
    )
}

@Composable
fun JokesContent(
    state: JokesUiState,
    onCategorySelected: (JokeCategory) -> Unit,
    onAnotherJoke: () -> Unit,
    onShowPunchline: () -> Unit,
    onRetry: () -> Unit,
    onResetCategories: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleFavorite: (Joke) -> Unit = {},
    onRemoveFavorite: (Int) -> Unit = {},
    onToggleFavoritesView: () -> Unit = {},
) {
    if (state.showingFavorites) {
        JokesFavoritesContent(
            favorites = state.favoritesList,
            onBackToJokes = onToggleFavoritesView,
            onRemoveFavorite = onRemoveFavorite,
            modifier = modifier
        )
        return
    }

    val currentJoke = state.joke
    val isErrorOrEmpty = (currentJoke == null) || (state.errorMessage != null)
    val isCurrentFavorite = currentJoke != null && state.favoriteIds.contains(currentJoke.id)

    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header bar with section title and Favorites Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(if (isErrorOrEmpty) R.string.jokes_header_alt else R.string.jokes_headline),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                val favLabel = stringResource(R.string.jokes_favorites_button)
                val favCountText = if (state.favoriteIds.isNotEmpty()) " (${state.favoriteIds.size})" else ""
                FilterChip(
                    selected = state.favoriteIds.isNotEmpty(),
                    onClick = onToggleFavoritesView,
                    label = {
                        Text(
                            text = "$favLabel$favCountText",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    leadingIcon = {
                        CurioIcon(
                            symbol = CurioSymbol.Favorite,
                            size = 18.sp,
                            tint = if (state.favoriteIds.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }

            if (isErrorOrEmpty) {
                Text(
                    text = stringResource(R.string.jokes_subtitle_alt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                when {
                    state.isLoading || state.isRetrying -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            LoadingContent(
                                title = stringResource(R.string.jokes_loading_title),
                                message = stringResource(R.string.jokes_loading_message)
                            )
                            Text(
                                text = stringResource(R.string.jokes_loading_footer),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    state.errorMessage != null -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ErrorContent(
                                title = stringResource(R.string.jokes_offline_title),
                                message = stringResource(R.string.jokes_offline_message),
                                onRetry = onRetry
                            )
                            Text(
                                text = stringResource(R.string.jokes_offline_footer),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            EmptyContent(
                                title = stringResource(R.string.jokes_empty_title),
                                message = stringResource(R.string.jokes_empty_message),
                                actionLabel = stringResource(R.string.jokes_reset_categories),
                                onAction = onResetCategories
                            )
                            Text(
                                text = stringResource(R.string.jokes_empty_footer),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CurioIcon(
                        symbol = CurioSymbol.Sparkles,
                        size = 18.sp,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.jokes_family_friendly),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Category chips selector
                JokeCategorySelector(
                    selectedCategory = state.category,
                    onCategorySelected = onCategorySelected
                )

                // Main protagonist card
                currentJoke?.let { joke ->
                    JokeCard(
                        joke = joke,
                        isPunchlineVisible = state.isPunchlineVisible,
                        onShowPunchline = onShowPunchline,
                        isFavorite = isCurrentFavorite,
                        onToggleFavorite = { onToggleFavorite(joke) }
                    )
                }

                // "Another joke" primary action button
                Button(
                    onClick = onAnotherJoke,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    enabled = !state.isLoading
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CurioIcon(
                            symbol = CurioSymbol.ArrowForward,
                            size = 20.sp,
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = stringResource(R.string.jokes_another_joke),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.jokes_footer_another),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun JokesFavoritesContent(
    favorites: List<Joke>,
    onBackToJokes: () -> Unit,
    onRemoveFavorite: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val punchlineStateMap = remember { mutableStateMapOf<Int, Boolean>() }

    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header with Back Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val backDescription = stringResource(R.string.jokes_favorites_back)
                IconButton(
                    onClick = onBackToJokes,
                    modifier = Modifier.semantics { contentDescription = backDescription }
                ) {
                    CurioIcon(
                        symbol = CurioSymbol.ArrowBack,
                        size = 24.sp,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = stringResource(R.string.jokes_favorites_title),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (favorites.isEmpty()) {
                EmptyContent(
                    title = stringResource(R.string.jokes_favorites_empty_title),
                    message = stringResource(R.string.jokes_favorites_empty_message),
                    actionLabel = stringResource(R.string.jokes_favorites_back),
                    onAction = onBackToJokes
                )
            } else {
                Text(
                    text = stringResource(R.string.jokes_favorites_count, favorites.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                favorites.forEach { joke ->
                    val isPunchlineVisible = punchlineStateMap[joke.id] ?: false
                    JokeCard(
                        joke = joke,
                        isPunchlineVisible = isPunchlineVisible,
                        onShowPunchline = { punchlineStateMap[joke.id] = true },
                        isFavorite = true,
                        onToggleFavorite = { onRemoveFavorite(joke.id) }
                    )
                }

                OutlinedButton(
                    onClick = onBackToJokes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.jokes_favorites_back),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

// Previews
@Preview(showBackground = true, name = "Two-Part Joke (Hidden Punchline)")
@Composable
private fun JokesContentPreviewTwoPartHidden() {
    PracticaAPIsTheme {
        JokesContent(
            state = JokesUiState(
                joke = Joke.TwoPart(
                    id = 1,
                    category = "Miscellaneous",
                    setup = "What do you call a bear with no teeth?",
                    delivery = "A gummy bear!"
                ),
                category = JokeCategory.ALL,
                isPunchlineVisible = false
            ),
            onCategorySelected = {},
            onAnotherJoke = {},
            onShowPunchline = {},
            onRetry = {},
            onResetCategories = {}
        )
    }
}

@Preview(showBackground = true, name = "Two-Part Joke (Revealed Punchline)")
@Composable
private fun JokesContentPreviewTwoPartRevealed() {
    PracticaAPIsTheme {
        JokesContent(
            state = JokesUiState(
                joke = Joke.TwoPart(
                    id = 1,
                    category = "Miscellaneous",
                    setup = "What do you call a bear with no teeth?",
                    delivery = "A gummy bear!"
                ),
                category = JokeCategory.ALL,
                isPunchlineVisible = true
            ),
            onCategorySelected = {},
            onAnotherJoke = {},
            onShowPunchline = {},
            onRetry = {},
            onResetCategories = {}
        )
    }
}

@Preview(showBackground = true, name = "Single Joke")
@Composable
private fun JokesContentPreviewSingle() {
    PracticaAPIsTheme {
        JokesContent(
            state = JokesUiState(
                joke = Joke.Single(
                    id = 2,
                    category = "Programming",
                    text = "My computer needs a break. It has too many windows open."
                ),
                category = JokeCategory.PROGRAMMING
            ),
            onCategorySelected = {},
            onAnotherJoke = {},
            onShowPunchline = {},
            onRetry = {},
            onResetCategories = {}
        )
    }
}

@Preview(showBackground = true, name = "Favorites View (Empty)")
@Composable
private fun JokesFavoritesEmptyPreview() {
    PracticaAPIsTheme {
        JokesFavoritesContent(
            favorites = emptyList(),
            onBackToJokes = {},
            onRemoveFavorite = {}
        )
    }
}

@Preview(showBackground = true, name = "Favorites View (With Items)")
@Composable
private fun JokesFavoritesListPreview() {
    PracticaAPIsTheme {
        JokesFavoritesContent(
            favorites = listOf(
                Joke.Single(id = 1, category = "Programming", text = "A SQL query walks into a bar..."),
                Joke.TwoPart(id = 2, category = "Misc", setup = "Why don't atoms trust each other?", delivery = "Because they make up everything!")
            ),
            onBackToJokes = {},
            onRemoveFavorite = {}
        )
    }
}

@Preview(showBackground = true, name = "Dark Theme", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun JokesContentPreviewDark() {
    PracticaAPIsTheme(darkTheme = true) {
        JokesContent(
            state = JokesUiState(
                joke = Joke.TwoPart(
                    id = 1,
                    category = "Miscellaneous",
                    setup = "What do you call a bear with no teeth?",
                    delivery = "A gummy bear!"
                ),
                category = JokeCategory.ALL,
                isPunchlineVisible = true
            ),
            onCategorySelected = {},
            onAnotherJoke = {},
            onShowPunchline = {},
            onRetry = {},
            onResetCategories = {}
        )
    }
}

@Preview(showBackground = true, name = "Error / Offline State")
@Composable
private fun JokesContentPreviewError() {
    PracticaAPIsTheme {
        JokesContent(
            state = JokesUiState(
                errorMessage = "No internet connection available"
            ),
            onCategorySelected = {},
            onAnotherJoke = {},
            onShowPunchline = {},
            onRetry = {},
            onResetCategories = {}
        )
    }
}
