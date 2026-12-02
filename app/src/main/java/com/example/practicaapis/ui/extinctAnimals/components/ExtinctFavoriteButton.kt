package com.example.practicaapis.ui.extinctAnimals.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.practicaapis.R
import com.example.practicaapis.ui.components.CurioIcon
import com.example.practicaapis.ui.components.CurioSymbol

/**
 * Botón de favorito accesible: es un toggle (TalkBack anuncia marcado/no marcado) con
 * un área táctil de 48dp, y el estado no depende solo del color: al guardarlo cambia
 * también el fondo del botón.
 */
@Composable
internal fun ExtinctFavoriteButton(
    animalName: String,
    isFavorite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.extinct_favorite_toggle, animalName)
    FilledIconToggleButton(
        checked = isFavorite,
        onCheckedChange = { onToggle() },
        modifier = modifier.size(48.dp).semantics { contentDescription = label },
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = Color.Transparent,
            contentColor = LocalContentColor.current,
            checkedContainerColor = colors.primaryContainer,
            checkedContentColor = colors.primary
        )
    ) {
        CurioIcon(if (isFavorite) CurioSymbol.Favorite else CurioSymbol.FavoriteBorder, size = 22.sp)
    }
}
