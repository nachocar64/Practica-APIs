package com.example.practicaapis.data.local.mlp

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mlp_search_queries")
data class MlpSearchQueryEntity(
    @PrimaryKey val normalizedQuery: String,
    val updatedAt: Long = System.currentTimeMillis()
)
