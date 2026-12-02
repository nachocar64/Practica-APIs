package com.example.practicaapis.ui.catFacts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.practicaapis.R
import com.example.practicaapis.model.CatBreed
import com.example.practicaapis.model.catBreedKey
import com.example.practicaapis.ui.catFacts.components.CatBreedCard
import com.example.practicaapis.ui.components.EmptyContent
import com.example.practicaapis.ui.components.ErrorContent
import com.example.practicaapis.ui.components.LoadingContent
import com.example.practicaapis.ui.components.CurioIcon
import com.example.practicaapis.ui.components.CurioSymbol

@Composable
fun CatScreen(
    modifier: Modifier = Modifier,
    onDetailOpenChanged: (Boolean) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onToggleTheme: () -> Unit = {}
) {
    val model: CatViewModel = viewModel(factory = CatViewModel.Factory)
    val state by model.state.collectAsStateWithLifecycle()
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val focus = LocalFocusManager.current
    val selected = (state.catalog + state.favorites).firstOrNull { catBreedKey(it.name) == selectedName }
    val closeDetail = { selectedName = null }
    val detailOpen = selectedName != null

    LaunchedEffect(state.localDataLoaded, selectedName, selected) {
        if (state.localDataLoaded && selectedName != null && selected == null) selectedName = null
    }

    LaunchedEffect(detailOpen, onDetailOpenChanged) {
        onDetailOpenChanged(detailOpen)
    }
    BackHandler(enabled = state.showingFavorites && !detailOpen) { model.showFavorites(false) }
    BackHandler(enabled = detailOpen, onBack = closeDetail)

    if (selected != null) {
        CatDetailScreen(
            selected,
            onBack = closeDetail,
            modifier = modifier,
            isFavorite = state.isFavorite(selected),
            onToggleFavorite = { model.toggleFavorite(selected) }
        )
    } else if (detailOpen) {
        LoadingContent(modifier)
    } else if (state.showingFavorites) {
        CatFavoritesContent(
            favorites = state.favorites,
            favoriteKeys = state.favoriteKeys,
            onBack = { model.showFavorites(false) },
            onBreedClick = { selectedName = catBreedKey(it.name) },
            onToggleFavorite = model::toggleFavorite,
            modifier = modifier
        )
    } else {
        CatCatalogContent(
            state = state,
            onQueryChange = model::changeQuery,
            onFilterChange = model::selectFilter,
            onBreedClick = {
                focus.clearFocus()
                selectedName = catBreedKey(it.name)
            },
            onToggleFavorite = model::toggleFavorite,
            onOpenFavorites = { model.showFavorites(true) },
            onRetry = model::reload,
            onClear = model::clearSearch,
            modifier = modifier,
            listState = listState
        )
    }
}

@Composable
internal fun CatCatalogContent(
    state: CatUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (CoatFilter) -> Unit,
    onBreedClick: (CatBreed) -> Unit,
    onToggleFavorite: (CatBreed) -> Unit,
    onOpenFavorites: () -> Unit,
    onRetry: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    val breeds = state.breeds
    val showStatus = (state.loading && state.catalog.isEmpty()) ||
        (state.error && state.catalog.isEmpty()) || breeds.isEmpty()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        stringResource(if (showStatus) R.string.cats_state_heading else R.string.cats_heading),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp, lineHeight = 36.sp)
                    )
                    if (showStatus) {
                        Text(
                            stringResource(R.string.cats_source),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (!state.loading || state.catalog.isNotEmpty()) {
                        OutlinedButton(onClick = onOpenFavorites, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            CurioIcon(CurioSymbol.Favorite)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.cats_favorites_button) + " (${state.favorites.size})")
                        }
                        OutlinedButton(
                            onClick = onRetry,
                            enabled = !state.refreshing,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text(stringResource(if (state.refreshing) R.string.cats_refreshing else R.string.cats_refresh)) }
                        CatSearchField(state.query, onQueryChange)
                        CatFilters(state.filter, onFilterChange)
                    }
                    if (!showStatus) {
                        Text(stringResource(R.string.cats_results), fontWeight = FontWeight.Medium)
                    }
                }
            }
            if (state.refreshing) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (state.error && state.catalog.isNotEmpty()) {
                item {
                    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.cats_update_error), Modifier.weight(1f))
                            TextButton(onClick = onRetry) { Text(stringResource(R.string.try_again)) }
                        }
                    }
                }
            }
            when {
                state.loading && state.catalog.isEmpty() -> item { LoadingContent() }
                state.error && state.catalog.isEmpty() -> item { ErrorContent(stringResource(R.string.cats_load_error), onRetry) }
                breeds.isEmpty() -> item {
                    EmptyContent(
                        title = stringResource(R.string.cats_empty_title),
                        message = stringResource(R.string.cats_empty_message),
                        onAction = if (state.query.isNotBlank() || state.filter != CoatFilter.All) onClear else null
                    )
                }
                else -> {
                    itemsIndexed(breeds.take(3), key = { _, breed -> breed.name }) { index, breed ->
                        CatBreedCard(
                            breed, featured = index == 0, onClick = { onBreedClick(breed) },
                            isFavorite = state.isFavorite(breed), onToggleFavorite = { onToggleFavorite(breed) }
                        )
                    }
                    item {
                        Text(
                            stringResource(R.string.cats_catalog_artwork),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    itemsIndexed(breeds.drop(3), key = { _, breed -> breed.name }) { _, breed ->
                        CatBreedCard(
                            breed, featured = false, onClick = { onBreedClick(breed) },
                            isFavorite = state.isFavorite(breed), onToggleFavorite = { onToggleFavorite(breed) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatFavoritesContent(
    favorites: List<CatBreed>,
    favoriteKeys: Set<String>,
    onBack: () -> Unit,
    onBreedClick: (CatBreed) -> Unit,
    onToggleFavorite: (CatBreed) -> Unit,
    modifier: Modifier = Modifier
) {
    val backLabel = stringResource(R.string.cats_favorites_back)
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 640.dp).fillMaxSize(),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp).semantics {
                        contentDescription = backLabel
                    }) { CurioIcon(CurioSymbol.ArrowBack) }
                    Text(stringResource(R.string.cats_favorites_title), style = MaterialTheme.typography.headlineSmall)
                }
            }
            if (favorites.isEmpty()) {
                item {
                    EmptyContent(
                        title = stringResource(R.string.cats_favorites_empty_title),
                        message = stringResource(R.string.cats_favorites_empty_message),
                        actionLabel = backLabel,
                        onAction = onBack
                    )
                }
            } else {
                itemsIndexed(favorites, key = { _, breed -> catBreedKey(breed.name) }) { _, breed ->
                    CatBreedCard(
                        breed = breed,
                        featured = false,
                        onClick = { onBreedClick(breed) },
                        isFavorite = catBreedKey(breed.name) in favoriteKeys,
                        onToggleFavorite = { onToggleFavorite(breed) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CatFilters(selected: CoatFilter, onSelect: (CoatFilter) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CoatFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(stringResource(filter.label)) },
                modifier = Modifier.heightIn(min = 48.dp).widthIn(min = if (filter == CoatFilter.SemiLong) 112.dp else 76.dp),
                shape = MaterialTheme.shapes.medium,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = colors.surface,
                    labelColor = colors.onSurfaceVariant,
                    selectedContainerColor = colors.primaryContainer,
                    selectedLabelColor = colors.primary
                ),
                border = null
            )
        }
    }
}

@Composable
private fun CatSearchField(query: String, onQueryChange: (String) -> Unit) {
    val label = stringResource(R.string.cats_search)
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(label) },
        leadingIcon = {
            Canvas(Modifier.size(24.dp)) {
                val stroke = 2.dp.toPx()
                drawCircle(
                    colors.onSurfaceVariant,
                    radius = size.width * 0.24f,
                    center = Offset(size.width * 0.4f, size.height * 0.4f),
                    style = Stroke(stroke)
                )
                drawLine(
                    colors.onSurfaceVariant,
                    Offset(size.width * 0.58f, size.height * 0.58f),
                    Offset(size.width * 0.8f, size.height * 0.8f),
                    stroke,
                    cap = StrokeCap.Round
                )
            }
        },
        trailingIcon = if (query.isEmpty()) null else {
            { TextButton(onClick = { onQueryChange("") }) { Text(stringResource(R.string.cats_clear)) } }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}
