package com.example.practicaapis.data.local.catFacts

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CatFavoriteDao {
    @Query("SELECT * FROM cat_facts_favorites ORDER BY savedAt DESC, key ASC")
    fun observeFavorites(): Flow<List<CatFavoriteEntity>>

    @Query("SELECT `key` FROM cat_facts_favorites")
    fun observeFavoriteKeys(): Flow<List<String>>

    @Query("SELECT * FROM cat_facts_favorites WHERE `key` = :key LIMIT 1")
    suspend fun getFavorite(key: String): CatFavoriteEntity?

    @Upsert
    suspend fun upsertFavorite(entity: CatFavoriteEntity)

    @Query("DELETE FROM cat_facts_favorites WHERE `key` = :key")
    suspend fun deleteFavorite(key: String): Int

    @Transaction
    suspend fun toggleFavorite(entity: CatFavoriteEntity): Boolean {
        if (deleteFavorite(entity.key) > 0) return false
        upsertFavorite(entity)
        return true
    }
}
