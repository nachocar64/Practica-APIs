package com.example.practicaapis.data.local.jokes

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "jokes_favorites")
data class JokesFavoriteEntity(
    @PrimaryKey val id: Int,
    val category: String,
    val type: String,
    val text: String? = null,
    val setup: String? = null,
    val delivery: String? = null,
    val savedAt: Long = System.currentTimeMillis()
)
