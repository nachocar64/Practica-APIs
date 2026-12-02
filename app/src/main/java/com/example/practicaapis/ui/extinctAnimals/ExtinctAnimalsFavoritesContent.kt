package com.example.practicaapis.ui.extinctAnimals

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.practicaapis.R
import com.example.practicaapis.model.ExtinctAnimal
import com.example.practicaapis.ui.components.CurioIcon
import com.example.practicaapis.ui.components.CurioSymbol
import com.example.practicaapis.ui.components.EmptyContent
import com.example.practicaapis.ui.extinctAnimals.components.ExtinctAnimalCard
import com.example.practicaapis.ui.theme.PracticaAPIsTheme

/** Vista local de favoritos dentro de la sección: se lee solo de Room, también sin red. */
@Composable
internal fun ExtinctAnimalsFavoritesContent(
    favorites: List<ExtinctAnimal>,
    onBack: () -> Unit,
    onAnimalClick: (ExtinctAnimal) -> Unit,
    onRemoveFavorite: (ExtinctAnimal) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = listState,
            modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 24.dp)
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val backLabel = stringResource(R.string.extinct_back_to_museum)
                    val backRotation = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 180f else 0f
                    FilledIconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = backLabel },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = colors.surface,
                            contentColor = colors.onSurface
                        )
                    ) {
                        CurioIcon(CurioSymbol.ArrowForward, Modifier.rotate(backRotation))
                    }
                    Text(
                        stringResource(R.string.extinct_favorites_title),
                        modifier = Modifier.semantics { heading() },
                        style = typography.titleLarge.copy(fontSize = 22.sp)
                    )
                }
            }

            if (favorites.isEmpty()) {
                item {
                    EmptyContent(
                        modifier = Modifier.padding(top = 16.dp),
                        title = stringResource(R.string.extinct_favorites_empty_title),
                        message = stringResource(R.string.extinct_favorites_empty_message),
                        actionLabel = stringResource(R.string.extinct_back_to_museum),
                        onAction = onBack
                    )
                }
            } else {
                item {
                    Column(
                        Modifier.padding(top = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            pluralStringResource(R.plurals.extinct_favorites_count, favorites.size, favorites.size),
                            style = typography.titleMedium.copy(fontSize = 20.sp, lineHeight = 24.sp)
                        )
                        Text(
                            stringResource(R.string.extinct_favorites_description),
                            style = typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                itemsIndexed(favorites, key = { _, animal -> animal.id }) { index, animal ->
                    ExtinctAnimalCard(
                        animal = animal,
                        isFirst = index == 0,
                        isLast = index == favorites.lastIndex,
                        isFavorite = true,
                        onToggleFavorite = { onRemoveFavorite(animal) },
                        onClick = { onAnimalClick(animal) }
                    )
                }
            }
        }
    }
}

private val previewFavorites = listOf(
    ExtinctAnimal(
        binomialName = "Raphus cucullatus",
        commonName = "Dodo",
        imageUrl = null,
        location = "Mauritius",
        lastRecord = "1662",
        description = null,
        wikipediaUrl = null
    ),
    ExtinctAnimal(
        binomialName = "Thylacinus cynocephalus",
        commonName = null,
        imageUrl = null,
        location = null,
        lastRecord = "1936",
        description = null,
        wikipediaUrl = null
    )
)

@Preview(name = "Favorites", widthDp = 412, heightDp = 760)
@Preview(name = "Favorites dark", widthDp = 412, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FavoritesPreview() {
    PracticaAPIsTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ExtinctAnimalsFavoritesContent(previewFavorites, onBack = {}, onAnimalClick = {}, onRemoveFavorite = {})
        }
    }
}

@Preview(name = "Favorites empty", widthDp = 412, heightDp = 760)
@Composable
private fun FavoritesEmptyPreview() {
    PracticaAPIsTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ExtinctAnimalsFavoritesContent(emptyList(), onBack = {}, onAnimalClick = {}, onRemoveFavorite = {})
        }
    }
}
