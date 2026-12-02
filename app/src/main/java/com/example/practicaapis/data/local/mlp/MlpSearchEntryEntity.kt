package com.example.practicaapis.data.local.mlp

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "mlp_search_entries",
    primaryKeys = ["normalizedQuery", "ponyId"],
    foreignKeys = [
        ForeignKey(
            entity = MlpSearchQueryEntity::class,
            parentColumns = ["normalizedQuery"],
            childColumns = ["normalizedQuery"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MlpCacheEntity::class,
            parentColumns = ["id"],
            childColumns = ["ponyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["ponyId"]),
        Index(value = ["normalizedQuery", "position"])
    ]
)
data class MlpSearchEntryEntity(
    val normalizedQuery: String,
    val ponyId: Int,
    val position: Int
)
