package com.example.practicaapis.data.mappers

import com.example.practicaapis.data.local.catFacts.CatFavoriteEntity
import com.example.practicaapis.data.local.catFacts.CatCacheEntity
import com.example.practicaapis.data.remote.catFacts.Data
import com.example.practicaapis.model.CatBreed
import com.example.practicaapis.model.catBreedKey

internal fun Data.toCatBreed(): CatBreed? {
    val name = breed.nonBlank() ?: return null
    return CatBreed(name, country.nonBlank(), origin.nonBlank(), coat.nonBlank(), pattern.nonBlank())
}

private fun String?.nonBlank(): String? = this?.trim()?.takeIf(String::isNotEmpty)

internal fun CatBreed.toFavoriteEntity(savedAt: Long) = CatFavoriteEntity(
    key = catBreedKey(name), name = name, country = country, origin = origin,
    coat = coat, pattern = pattern, savedAt = savedAt
)

internal fun CatFavoriteEntity.toCatBreed() = CatBreed(name, country, origin, coat, pattern)

internal fun CatBreed.toCacheEntity(position: Int) = CatCacheEntity(
    key = catBreedKey(name), name = name, country = country, origin = origin,
    coat = coat, pattern = pattern, position = position
)

internal fun CatCacheEntity.toCatBreed() = CatBreed(name, country, origin, coat, pattern)
