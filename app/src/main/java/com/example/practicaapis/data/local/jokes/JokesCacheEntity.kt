package com.example.practicaapis.data.local.jokes

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "jokes_cache")
data class JokesCacheEntity(
    @PrimaryKey val requestedCategory: String,
    val id: Int,
    val category: String,
    val type: String,
    val text: String? = null,
    val setup: String? = null,
    val delivery: String? = null,
    val cachedAt: Long = System.currentTimeMillis()
)
