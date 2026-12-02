package com.example.practicaapis.data.local.extinctAnimals

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ExtinctAnimalsFavoriteDao {

    /** Favoritos del más reciente al más antiguo; el id desempata guardados en el mismo instante. */
    @Query("SELECT * FROM extinct_animals_favorites ORDER BY savedAt DESC, id ASC")
    fun observeFavorites(): Flow<List<ExtinctAnimalsFavoriteEntity>>

    @Query("SELECT id FROM extinct_animals_favorites")
    fun observeFavoriteIds(): Flow<List<String>>

    @Query("SELECT * FROM extinct_animals_favorites WHERE id = :id LIMIT 1")
    suspend fun getFavorite(id: String): ExtinctAnimalsFavoriteEntity?

    /** Si ya era favorito no se reemplaza, para conservar su fecha de guardado original. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFavorite(entity: ExtinctAnimalsFavoriteEntity): Long

    @Query("DELETE FROM extinct_animals_favorites WHERE id = :id")
    suspend fun deleteFavorite(id: String): Int

    /**
     * Alterna el favorito de forma atómica y devuelve el estado final.
     * Dos pulsaciones seguidas siempre terminan en el estado inicial.
     */
    @Transaction
    suspend fun toggleFavorite(entity: ExtinctAnimalsFavoriteEntity): Boolean {
        if (deleteFavorite(entity.id) > 0) return false
        insertFavorite(entity)
        return true
    }
}
