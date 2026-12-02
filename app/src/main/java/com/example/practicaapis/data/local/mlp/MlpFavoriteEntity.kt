package com.example.practicaapis.data.local.mlp

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mlp_favorites")
data class MlpFavoriteEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val alias: String? = null,
    val images: List<String> = emptyList(),
    val species: List<String> = emptyList(),
    val occupation: String? = null,
    val residence: String? = null,
    val sex: String? = null,
    val url: String? = null,
    val savedAt: Long = System.currentTimeMillis()
)
