package com.example.practicaapis.data.local.mlp

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MlpCacheDao {
    @Query(
        """
        SELECT mlp_cache.* FROM mlp_cache
        INNER JOIN mlp_catalog_entries ON mlp_cache.id = mlp_catalog_entries.ponyId
        ORDER BY mlp_catalog_entries.position ASC
        """
    )
    fun observeCatalog(): Flow<List<MlpCacheEntity>>

    @Query("SELECT * FROM mlp_catalog_state WHERE id = 0 LIMIT 1")
    fun observeCatalogState(): Flow<MlpCatalogStateEntity?>

    @Query("SELECT * FROM mlp_catalog_state WHERE id = 0 LIMIT 1")
    suspend fun getCatalogState(): MlpCatalogStateEntity?

    @Query("SELECT MAX(position) FROM mlp_catalog_entries")
    suspend fun getMaxCatalogPosition(): Int?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPonyIgnore(entity: MlpCacheEntity)

    @Upsert
    suspend fun upsertPony(entity: MlpCacheEntity)

    @Upsert
    suspend fun upsertPonies(entities: List<MlpCacheEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCatalogEntriesIgnore(entries: List<MlpCatalogEntryEntity>)

    @Upsert
    suspend fun upsertCatalogState(state: MlpCatalogStateEntity)

    @Transaction
    suspend fun saveCatalogPage(
        ponies: List<MlpCacheEntity>,
        nextOffset: Int,
        hasMore: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    ) {
        if (ponies.isNotEmpty()) {
            upsertPonies(ponies)
            val startPosition = (getMaxCatalogPosition() ?: -1) + 1
            val entries = ponies.mapIndexed { index, pony ->
                MlpCatalogEntryEntity(
                    ponyId = pony.id,
                    position = startPosition + index
                )
            }
            insertCatalogEntriesIgnore(entries)
        }
        upsertCatalogState(
            MlpCatalogStateEntity(
                id = MlpCatalogStateEntity.SINGLETON_ID,
                nextOffset = nextOffset,
                hasMore = hasMore,
                updatedAt = updatedAt
            )
        )
    }

    @Query("SELECT EXISTS(SELECT 1 FROM mlp_search_queries WHERE normalizedQuery = :normalizedQuery)")
    fun observeHasSearchQuery(normalizedQuery: String): Flow<Boolean>

    @Query(
        """
        SELECT mlp_cache.* FROM mlp_cache
        INNER JOIN mlp_search_entries ON mlp_cache.id = mlp_search_entries.ponyId
        WHERE mlp_search_entries.normalizedQuery = :normalizedQuery
        ORDER BY mlp_search_entries.position ASC
        """
    )
    fun observeRemoteSearchResults(normalizedQuery: String): Flow<List<MlpCacheEntity>>

    @Query(
        """
        SELECT * FROM mlp_cache
        WHERE LOWER(name) LIKE :escapedPattern ESCAPE '\'
           OR CAST(id AS TEXT) = :exactQuery
        ORDER BY name ASC, id ASC
        """
    )
    fun observeLocalSearchResults(escapedPattern: String, exactQuery: String): Flow<List<MlpCacheEntity>>

    @Upsert
    suspend fun upsertSearchQuery(entity: MlpSearchQueryEntity)

    @Query("DELETE FROM mlp_search_entries WHERE normalizedQuery = :normalizedQuery")
    suspend fun deleteSearchEntriesForQuery(normalizedQuery: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearchEntries(entries: List<MlpSearchEntryEntity>)

    @Transaction
    suspend fun saveSearchResults(
        normalizedQuery: String,
        ponies: List<MlpCacheEntity>,
        updatedAt: Long = System.currentTimeMillis()
    ) {
        if (ponies.isNotEmpty()) {
            upsertPonies(ponies)
        }
        upsertSearchQuery(
            MlpSearchQueryEntity(
                normalizedQuery = normalizedQuery,
                updatedAt = updatedAt
            )
        )
        deleteSearchEntriesForQuery(normalizedQuery)
        if (ponies.isNotEmpty()) {
            insertSearchEntries(
                ponies.mapIndexed { index, pony ->
                    MlpSearchEntryEntity(
                        normalizedQuery = normalizedQuery,
                        ponyId = pony.id,
                        position = index
                    )
                }
            )
        }
    }

    @Query("SELECT * FROM mlp_cache WHERE id = :id LIMIT 1")
    fun observePonyById(id: Int): Flow<MlpCacheEntity?>

    @Query("SELECT * FROM mlp_cache WHERE id = :id LIMIT 1")
    suspend fun getPonyById(id: Int): MlpCacheEntity?
}
