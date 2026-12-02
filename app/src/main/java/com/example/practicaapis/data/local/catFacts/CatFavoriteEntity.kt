package com.example.practicaapis.data.local.catFacts

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cat_facts_favorites")
data class CatFavoriteEntity(
    @PrimaryKey val key: String,
    val name: String,
    val country: String?,
    val origin: String?,
    val coat: String?,
    val pattern: String?,
    val savedAt: Long
)
