package com.example.practicaapis.data.local.jokes

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface JokesCacheDao {
    @Query("SELECT * FROM jokes_cache WHERE requestedCategory = :category LIMIT 1")
    fun observeJokeForCategory(category: String): Flow<JokesCacheEntity?>

    @Query("SELECT * FROM jokes_cache WHERE requestedCategory = :category LIMIT 1")
    suspend fun getJokeForCategory(category: String): JokesCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCache(entity: JokesCacheEntity)

    @Transaction
    suspend fun saveJokeCache(requestedCategory: String, entity: JokesCacheEntity) {
        insertCache(entity.copy(requestedCategory = requestedCategory))
        if (entity.category.isNotBlank() && entity.category != requestedCategory) {
            insertCache(entity.copy(requestedCategory = entity.category))
        }
    }

    @Query("DELETE FROM jokes_cache")
    suspend fun clearCache()
}
