package com.example.practicaapis.data.local.catFacts

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CatCacheDao {
    @Query("SELECT * FROM cat_facts_cache ORDER BY position ASC")
    fun observeCatalog(): Flow<List<CatCacheEntity>>

    @Query("SELECT * FROM cat_facts_cache ORDER BY position ASC")
    suspend fun getCatalog(): List<CatCacheEntity>

    @Query("SELECT * FROM cat_facts_cache WHERE `key` = :key LIMIT 1")
    suspend fun getBreed(key: String): CatCacheEntity?

    @Query("SELECT * FROM cat_facts_catalog_state WHERE id = 0 LIMIT 1")
    suspend fun getCatalogState(): CatCatalogStateEntity?

    @Query("DELETE FROM cat_facts_cache")
    suspend fun clearCatalog()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCatalog(entries: List<CatCacheEntity>)

    @Upsert
    suspend fun upsertCatalogState(state: CatCatalogStateEntity)

    @Transaction
    suspend fun replaceCatalog(entries: List<CatCacheEntity>, syncedAt: Long) {
        clearCatalog()
        insertCatalog(entries)
        upsertCatalogState(CatCatalogStateEntity(fullySynced = true, syncedAt = syncedAt))
    }
}
