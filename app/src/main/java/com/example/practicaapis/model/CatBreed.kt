package com.example.practicaapis.model

import java.util.Locale

data class CatBreed(
    val name: String,
    val country: String?,
    val origin: String?,
    val coat: String?,
    val pattern: String?
)

internal fun catBreedKey(name: String): String = name.trim().lowercase(Locale.ROOT)
