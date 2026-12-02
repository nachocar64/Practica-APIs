package com.example.practicaapis.data.local.extinctAnimals

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Animal descubierto y guardado como caché local. Es la fuente de verdad del museo:
 * la red solo escribe aquí y la UI solo lee de aquí.
 *
 * - [id]: identidad normalizada (`binomialName.lowercase()`), evita duplicados por nombre científico.
 * - [discoveryOrder]: orden determinista de la colección; se asigna en el primer descubrimiento
 *   y se conserva si el mismo animal vuelve a aparecer.
 * - [lastDiscoveredAt]: última vez que la API devolvió este animal.
 */
@Entity(
    tableName = "extinct_animals_cache",
    indices = [Index(value = ["discoveryOrder"], unique = true)]
)
data class ExtinctAnimalsCacheEntity(
    @PrimaryKey val id: String,
    val binomialName: String,
    val commonName: String?,
    val imageUrl: String?,
    val location: String?,
    val lastRecord: String?,
    val description: String?,
    val wikipediaUrl: String?,
    val discoveryOrder: Long,
    val lastDiscoveredAt: Long
)

/**
 * Metadato de una sola fila con el último animal mostrado como destacado.
 * Se escribe en la misma transacción que el animal.
 */
@Entity(tableName = "extinct_animals_discovery_state")
data class ExtinctAnimalsDiscoveryStateEntity(
    @PrimaryKey val slot: Int = SINGLE_SLOT,
    val featuredAnimalId: String,
    val updatedAt: Long
) {
    companion object {
        const val SINGLE_SLOT = 0
    }
}
