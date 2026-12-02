package com.example.practicaapis.data

import com.example.practicaapis.data.local.catFacts.CatFavoriteDao
import com.example.practicaapis.data.mappers.toCatBreed
import com.example.practicaapis.data.mappers.toFavoriteEntity
import com.example.practicaapis.model.CatBreed
import com.example.practicaapis.model.catBreedKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CatFavoritesRepository(
    private val dao: CatFavoriteDao,
    private val clock: () -> Long = System::currentTimeMillis
) {
    fun observeFavorites(): Flow<List<CatBreed>> =
        dao.observeFavorites().map { rows -> rows.map { it.toCatBreed() } }

    fun observeFavoriteKeys(): Flow<Set<String>> =
        dao.observeFavoriteKeys().map { it.toSet() }

    suspend fun addFavorite(breed: CatBreed) = dao.upsertFavorite(breed.toFavoriteEntity(clock()))

    suspend fun removeFavorite(breed: CatBreed) {
        dao.deleteFavorite(catBreedKey(breed.name))
    }

    suspend fun toggleFavorite(breed: CatBreed): Boolean =
        dao.toggleFavorite(breed.toFavoriteEntity(clock()))
}
