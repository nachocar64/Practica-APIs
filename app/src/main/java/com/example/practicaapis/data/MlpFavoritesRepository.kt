package com.example.practicaapis.data

import com.example.practicaapis.data.local.mlp.MlpFavoriteDao
import com.example.practicaapis.data.mappers.toFavoriteEntity
import com.example.practicaapis.data.mappers.toPony
import com.example.practicaapis.model.Pony
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MlpFavoritesRepository(
    private val dao: MlpFavoriteDao
) {
    private val mutationMutex = Mutex()

    fun getFavorites(): Flow<List<Pony>> =
        dao.getAllFavorites().map { entities -> entities.map { it.toPony() } }

    fun getFavoriteIds(): Flow<Set<Int>> =
        dao.getFavoriteIds().map { ids -> ids.toSet() }

    suspend fun getFavoriteById(id: Int): Pony? =
        dao.getFavoriteById(id)?.toPony()

    suspend fun addFavorite(pony: Pony) = mutationMutex.withLock {
        dao.upsertFavorite(pony.toFavoriteEntity())
    }

    suspend fun removeFavorite(id: Int) = mutationMutex.withLock {
        dao.deleteFavoriteById(id)
    }

    suspend fun toggleFavorite(pony: Pony): Boolean = mutationMutex.withLock {
        dao.toggleFavorite(pony.toFavoriteEntity())
    }
}
