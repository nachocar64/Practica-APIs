package com.example.practicaapis.data.mappers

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
