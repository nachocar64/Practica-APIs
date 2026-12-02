package com.example.practicaapis.data

import com.example.practicaapis.data.local.extinctAnimals.ExtinctAnimalsFavoriteDao
import com.example.practicaapis.data.local.extinctAnimals.ExtinctAnimalsFavoriteEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** DAO en memoria con la misma semántica que las consultas SQL, para pruebas JVM sin Android. */
internal class FakeExtinctAnimalsFavoriteDao : ExtinctAnimalsFavoriteDao {
    val rows = MutableStateFlow<Map<String, ExtinctAnimalsFavoriteEntity>>(emptyMap())

    override fun observeFavorites(): Flow<List<ExtinctAnimalsFavoriteEntity>> =
        rows.map { map -> map.values.sortedWith(compareByDescending<ExtinctAnimalsFavoriteEntity> { it.savedAt }.thenBy { it.id }) }

    override fun observeFavoriteIds(): Flow<List<String>> = rows.map { it.keys.toList() }

    override suspend fun getFavorite(id: String): ExtinctAnimalsFavoriteEntity? = rows.value[id]

    override suspend fun insertFavorite(entity: ExtinctAnimalsFavoriteEntity): Long {
        if (entity.id in rows.value) return -1
        rows.update { it + (entity.id to entity) }
        return 1
    }

    override suspend fun deleteFavorite(id: String): Int {
        val existed = id in rows.value
        rows.update { it - id }
        return if (existed) 1 else 0
    }
}
