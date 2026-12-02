package com.example.practicaapis.data

import com.example.practicaapis.data.local.catFacts.CatFavoriteDao
import com.example.practicaapis.data.local.catFacts.CatFavoriteEntity
import com.example.practicaapis.data.mappers.toCatBreed
import com.example.practicaapis.data.mappers.toFavoriteEntity
import com.example.practicaapis.model.CatBreed
import com.example.practicaapis.model.catBreedKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatPersistenceUnitTest {
    private val breed = CatBreed("  LaPerm  ", null, "Mutation", null, "Rex")

    @Test
    fun keyAndMappersPreserveIdentityAndNullableFields() {
        val entity = breed.toFavoriteEntity(7L)
        assertEquals("laperm", catBreedKey(breed.name))
        assertEquals("laperm", entity.key)
        assertEquals(breed, entity.toCatBreed())
        assertNull(entity.country)
        assertNull(entity.coat)
    }

    @Test
    fun repositoryObservesAndTogglesFullFavorites() = runBlocking {
        val dao = FakeFavoriteDao()
        val repository = CatFavoritesRepository(dao) { 9L }

        assertTrue(repository.toggleFavorite(breed))
        assertEquals(listOf(breed), repository.observeFavorites().first())
        assertEquals(setOf("laperm"), repository.observeFavoriteKeys().first())
        assertFalse(repository.toggleFavorite(breed.copy(name = "laperm")))
        assertTrue(repository.observeFavorites().first().isEmpty())
    }

    private class FakeFavoriteDao : CatFavoriteDao {
        private val rows = MutableStateFlow<Map<String, CatFavoriteEntity>>(emptyMap())
        override fun observeFavorites() = rows.map { it.values.sortedByDescending(CatFavoriteEntity::savedAt) }
        override fun observeFavoriteKeys() = rows.map { it.keys.toList() }
        override suspend fun getFavorite(key: String) = rows.value[key]
        override suspend fun upsertFavorite(entity: CatFavoriteEntity) {
            rows.value += entity.key to entity
        }
        override suspend fun deleteFavorite(key: String): Int {
            if (key !in rows.value) return 0
            rows.value -= key
            return 1
        }
    }
}
