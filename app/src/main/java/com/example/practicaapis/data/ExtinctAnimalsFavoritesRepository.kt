package com.example.practicaapis.data

import com.example.practicaapis.data.local.extinctAnimals.ExtinctAnimalsFavoriteDao
import com.example.practicaapis.data.mappers.toExtinctAnimal
import com.example.practicaapis.data.mappers.toFavoriteEntity
import com.example.practicaapis.model.ExtinctAnimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Favoritos de Extinct Animals. La UI solo ve [ExtinctAnimal], nunca entidades de Room. */
class ExtinctAnimalsFavoritesRepository(
    private val dao: ExtinctAnimalsFavoriteDao,
    private val clock: () -> Long = System::currentTimeMillis
) {
    fun observeFavorites(): Flow<List<ExtinctAnimal>> =
        dao.observeFavorites().map { entities -> entities.map { it.toExtinctAnimal() } }

    fun observeFavoriteIds(): Flow<Set<String>> =
        dao.observeFavoriteIds().map { it.toSet() }

    suspend fun addFavorite(animal: ExtinctAnimal) {
        dao.insertFavorite(animal.toFavoriteEntity(savedAt = clock()))
    }

    suspend fun removeFavorite(id: String) {
        dao.deleteFavorite(id)
    }

    /** Devuelve `true` si el animal quedó guardado como favorito. */
    suspend fun toggleFavorite(animal: ExtinctAnimal): Boolean =
        dao.toggleFavorite(animal.toFavoriteEntity(savedAt = clock()))
}
