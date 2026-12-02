package com.example.practicaapis.data.local.catFacts

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cat_facts_cache",
    indices = [Index(value = ["position"], unique = true)]
)
data class CatCacheEntity(
    @PrimaryKey val key: String,
    val name: String,
    val country: String?,
    val origin: String?,
    val coat: String?,
    val pattern: String?,
    val position: Int
)

@Entity(tableName = "cat_facts_catalog_state")
data class CatCatalogStateEntity(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val fullySynced: Boolean,
    val syncedAt: Long
) {
    companion object { const val SINGLE_ROW = 0 }
}
