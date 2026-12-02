package com.example.practicaapis.data.local.extinctAnimals

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ExtinctAnimalsCacheDao {

    /** Colección local, del descubrimiento más reciente al más antiguo. */
    @Query("SELECT * FROM extinct_animals_cache ORDER BY discoveryOrder DESC")
    fun observeCollection(): Flow<List<ExtinctAnimalsCacheEntity>>

    /** Último animal mostrado como destacado, o null si todavía no hay ninguno guardado. */
    @Query(
        """
        SELECT cache.* FROM extinct_animals_cache AS cache
        INNER JOIN extinct_animals_discovery_state AS state ON cache.id = state.featuredAnimalId
        WHERE state.slot = 0
        LIMIT 1
        """
    )
    fun observeFeatured(): Flow<ExtinctAnimalsCacheEntity?>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM extinct_animals_cache AS cache
            INNER JOIN extinct_animals_discovery_state AS state ON cache.id = state.featuredAnimalId
            WHERE state.slot = 0
        )
        """
    )
    suspend fun hasFeatured(): Boolean

    @Query("SELECT discoveryOrder FROM extinct_animals_cache WHERE id = :id")
    suspend fun getDiscoveryOrder(id: String): Long?

    @Query("SELECT COALESCE(MAX(discoveryOrder), 0) FROM extinct_animals_cache")
    suspend fun getMaxDiscoveryOrder(): Long

    @Upsert
    suspend fun upsertAnimal(entity: ExtinctAnimalsCacheEntity)

    @Upsert
    suspend fun upsertDiscoveryState(state: ExtinctAnimalsDiscoveryStateEntity)

    /**
     * Guarda un animal descubierto y lo marca como destacado, todo en una transacción.
     * Si el animal ya existía se actualizan sus datos sin duplicarlo ni cambiar su posición.
     * Ignora el [ExtinctAnimalsCacheEntity.discoveryOrder] recibido y calcula el correcto.
     * No toca la tabla de favoritos.
     */
    @Transaction
    suspend fun saveDiscovery(discovered: ExtinctAnimalsCacheEntity) {
        val order = getDiscoveryOrder(discovered.id) ?: (getMaxDiscoveryOrder() + 1)
        upsertAnimal(discovered.copy(discoveryOrder = order))
        upsertDiscoveryState(
            ExtinctAnimalsDiscoveryStateEntity(
                featuredAnimalId = discovered.id,
                updatedAt = discovered.lastDiscoveredAt
            )
        )
    }
}
