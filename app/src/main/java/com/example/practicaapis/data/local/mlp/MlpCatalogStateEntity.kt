package com.example.practicaapis.data.local.mlp

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mlp_catalog_state")
data class MlpCatalogStateEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val nextOffset: Int = 0,
    val hasMore: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val SINGLETON_ID = 0
    }
}
