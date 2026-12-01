package com.example.practicaapis.data.local.jokes

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface JokesFavoriteDao {
    @Query("SELECT * FROM jokes_favorites ORDER BY savedAt DESC")
    fun getAllFavorites(): Flow<List<JokesFavoriteEntity>>

    @Query("SELECT id FROM jokes_favorites")
    fun getFavoriteIds(): Flow<List<Int>>

    @Query("SELECT * FROM jokes_favorites WHERE id = :id LIMIT 1")
    suspend fun getFavoriteById(id: Int): JokesFavoriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: JokesFavoriteEntity)

    @Query("DELETE FROM jokes_favorites WHERE id = :id")
    suspend fun deleteFavoriteById(id: Int)

    @Delete
    suspend fun deleteFavorite(entity: JokesFavoriteEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM jokes_favorites WHERE id = :id)")
    suspend fun isFavorite(id: Int): Boolean
}
