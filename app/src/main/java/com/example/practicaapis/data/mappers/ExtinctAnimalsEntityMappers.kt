package com.example.practicaapis.data.mappers

import com.example.practicaapis.data.local.extinctAnimals.ExtinctAnimalsCacheEntity
import com.example.practicaapis.data.local.extinctAnimals.ExtinctAnimalsFavoriteEntity
import com.example.practicaapis.model.ExtinctAnimal

internal fun ExtinctAnimal.toFavoriteEntity(savedAt: Long): ExtinctAnimalsFavoriteEntity =
    ExtinctAnimalsFavoriteEntity(
        id = id,
        binomialName = binomialName,
        commonName = commonName,
        imageUrl = imageUrl,
        location = location,
        lastRecord = lastRecord,
        description = description,
        wikipediaUrl = wikipediaUrl,
        savedAt = savedAt
    )

internal fun ExtinctAnimalsFavoriteEntity.toExtinctAnimal(): ExtinctAnimal =
    ExtinctAnimal(
        binomialName = binomialName,
        commonName = commonName,
        imageUrl = imageUrl,
        location = location,
        lastRecord = lastRecord,
        description = description,
        wikipediaUrl = wikipediaUrl
    )

/**
 * El [ExtinctAnimalsCacheEntity.discoveryOrder] lo asigna
 * [com.example.practicaapis.data.local.extinctAnimals.ExtinctAnimalsCacheDao.saveDiscovery].
 */
internal fun ExtinctAnimal.toCacheEntity(discoveredAt: Long): ExtinctAnimalsCacheEntity =
    ExtinctAnimalsCacheEntity(
        id = id,
        binomialName = binomialName,
        commonName = commonName,
        imageUrl = imageUrl,
        location = location,
        lastRecord = lastRecord,
        description = description,
        wikipediaUrl = wikipediaUrl,
        discoveryOrder = 0,
        lastDiscoveredAt = discoveredAt
    )

internal fun ExtinctAnimalsCacheEntity.toExtinctAnimal(): ExtinctAnimal =
    ExtinctAnimal(
        binomialName = binomialName,
        commonName = commonName,
        imageUrl = imageUrl,
        location = location,
        lastRecord = lastRecord,
        description = description,
        wikipediaUrl = wikipediaUrl
    )
