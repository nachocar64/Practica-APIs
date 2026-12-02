package com.example.practicaapis.data

import com.example.practicaapis.data.local.extinctAnimals.ExtinctAnimalsCacheDao
import com.example.practicaapis.data.local.extinctAnimals.ExtinctAnimalsCacheEntity
import com.example.practicaapis.data.local.extinctAnimals.ExtinctAnimalsDiscoveryStateEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Caché en memoria con la semántica de las consultas SQL. Hereda la lógica real de
 * [ExtinctAnimalsCacheDao.saveDiscovery], así que las pruebas ejercitan ese algoritmo.
 */
internal class FakeExtinctAnimalsCacheDao : ExtinctAnimalsCacheDao {
    val animals = MutableStateFlow<Map<String, ExtinctAnimalsCacheEntity>>(emptyMap())
    val discoveryState = MutableStateFlow<ExtinctAnimalsDiscoveryStateEntity?>(null)
    var failWrites = false

    override fun observeCollection(): Flow<List<ExtinctAnimalsCacheEntity>> =
        animals.map { map -> map.values.sortedByDescending { it.discoveryOrder } }

    override fun observeFeatured(): Flow<ExtinctAnimalsCacheEntity?> =
        combine(animals, discoveryState) { map, state -> state?.let { map[it.featuredAnimalId] } }

    override suspend fun hasFeatured(): Boolean =
        discoveryState.value?.let { it.featuredAnimalId in animals.value } == true

    override suspend fun getDiscoveryOrder(id: String): Long? = animals.value[id]?.discoveryOrder

    override suspend fun getMaxDiscoveryOrder(): Long = animals.value.values.maxOfOrNull { it.discoveryOrder } ?: 0

    override suspend fun upsertAnimal(entity: ExtinctAnimalsCacheEntity) {
        check(!failWrites) { "disk full" }
        animals.update { it + (entity.id to entity) }
    }

    override suspend fun upsertDiscoveryState(state: ExtinctAnimalsDiscoveryStateEntity) {
        check(!failWrites) { "disk full" }
        discoveryState.value = state
    }
}
