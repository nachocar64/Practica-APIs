package com.example.practicaapis.data.local.extinctAnimals

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Animal guardado por el usuario. Conserva todos los campos del modelo para poder
 * mostrarlo sin red aunque no exista en la caché principal.
 *
 * [id] es la identidad normalizada del modelo (`binomialName.lowercase()`); el nombre
 * científico original se guarda aparte para no perder su formato.
 */
@Entity(tableName = "extinct_animals_favorites")
data class ExtinctAnimalsFavoriteEntity(
    @PrimaryKey val id: String,
    val binomialName: String,
    val commonName: String?,
    val imageUrl: String?,
    val location: String?,
    val lastRecord: String?,
    val description: String?,
    val wikipediaUrl: String?,
    val savedAt: Long
)
