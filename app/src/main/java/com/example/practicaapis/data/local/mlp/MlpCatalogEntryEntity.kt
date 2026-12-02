package com.example.practicaapis.data.local.mlp

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "mlp_catalog_entries",
    foreignKeys = [
        ForeignKey(
            entity = MlpCacheEntity::class,
            parentColumns = ["id"],
            childColumns = ["ponyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["position"])]
)
data class MlpCatalogEntryEntity(
    @PrimaryKey val ponyId: Int,
    val position: Int
)
