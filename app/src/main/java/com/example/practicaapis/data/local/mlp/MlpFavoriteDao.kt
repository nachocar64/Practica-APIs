package com.example.practicaapis.data.local.mlp

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MlpFavoriteDao {
    @Query("SELECT * FROM mlp_favorites ORDER BY savedAt DESC, id ASC")
    fun getAllFavorites(): Flow<List<MlpFavoriteEntity>>

    @Query("SELECT id FROM mlp_favorites")
    fun getFavoriteIds(): Flow<List<Int>>

    @Query("SELECT * FROM mlp_favorites WHERE id = :id LIMIT 1")
    suspend fun getFavoriteById(id: Int): MlpFavoriteEntity?

    @Upsert
    suspend fun upsertFavorite(entity: MlpFavoriteEntity)

    @Query("DELETE FROM mlp_favorites WHERE id = :id")
    suspend fun deleteFavoriteById(id: Int)

    @Delete
    suspend fun deleteFavorite(entity: MlpFavoriteEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM mlp_favorites WHERE id = :id)")
    suspend fun isFavorite(id: Int): Boolean

    @Transaction
    suspend fun toggleFavorite(entity: MlpFavoriteEntity): Boolean {
        return if (isFavorite(entity.id)) {
            deleteFavoriteById(entity.id)
            false
        } else {
            upsertFavorite(entity)
            true
        }
    }
}
