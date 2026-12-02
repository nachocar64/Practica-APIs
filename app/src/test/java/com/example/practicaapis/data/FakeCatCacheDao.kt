package com.example.practicaapis.data

import com.example.practicaapis.data.local.catFacts.CatCacheDao
import com.example.practicaapis.data.local.catFacts.CatCacheEntity
import com.example.practicaapis.data.local.catFacts.CatCatalogStateEntity
import kotlinx.coroutines.flow.MutableStateFlow

class FakeCatCacheDao : CatCacheDao {
    val rows = MutableStateFlow<List<CatCacheEntity>>(emptyList())
    var state: CatCatalogStateEntity? = null
    override fun observeCatalog() = rows
    override suspend fun getCatalog() = rows.value.sortedBy(CatCacheEntity::position)
    override suspend fun getBreed(key: String) = rows.value.firstOrNull { it.key == key }
    override suspend fun getCatalogState() = state
    override suspend fun clearCatalog() { rows.value = emptyList() }
    override suspend fun insertCatalog(entries: List<CatCacheEntity>) { rows.value = entries }
    override suspend fun upsertCatalogState(state: CatCatalogStateEntity) { this.state = state }
    override suspend fun replaceCatalog(entries: List<CatCacheEntity>, syncedAt: Long) {
        rows.value = entries
        state = CatCatalogStateEntity(fullySynced = true, syncedAt = syncedAt)
    }
}
