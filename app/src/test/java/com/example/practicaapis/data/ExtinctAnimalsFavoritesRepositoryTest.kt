package com.example.practicaapis.data

import com.example.practicaapis.data.mappers.toExtinctAnimal
import com.example.practicaapis.data.mappers.toFavoriteEntity
import com.example.practicaapis.model.ExtinctAnimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtinctAnimalsFavoritesRepositoryTest {

    private val dodo = ExtinctAnimal(
        binomialName = "Raphus cucullatus",
        commonName = "Dodo",
        imageUrl = "https://upload.wikimedia.org/wikipedia/commons/dodo.png",
        location = "Mauritius",
        lastRecord = "1662",
        description = "A flightless bird.",
        wikipediaUrl = "https://en.wikipedia.org/wiki/Dodo"
    )

    /** Animal con todos los campos opcionales en null y mayúsculas en el nombre científico. */
    private val thylacine = ExtinctAnimal(
        binomialName = "Thylacinus Cynocephalus",
        commonName = null,
        imageUrl = null,
        location = null,
        lastRecord = null,
        description = null,
        wikipediaUrl = null
    )

    @Test
    fun entityMappingIsLosslessIncludingNulls() {
        listOf(dodo, thylacine).forEach { animal ->
            val entity = animal.toFavoriteEntity(savedAt = 42L)
            assertEquals(animal.id, entity.id)
            assertEquals(42L, entity.savedAt)
            assertEquals(animal, entity.toExtinctAnimal())
        }
    }

    @Test
    fun identityIsNormalizedButScientificNameIsPreserved() {
        val entity = thylacine.toFavoriteEntity(savedAt = 1L)
        assertEquals("thylacinus cynocephalus", entity.id)
        assertEquals("Thylacinus Cynocephalus", entity.binomialName)
    }

    @Test
    fun favoritesAreListedNewestFirst() = runBlocking {
        var now = 1_000L
        val repository = ExtinctAnimalsFavoritesRepository(FakeExtinctAnimalsFavoriteDao()) { now }
        repository.addFavorite(dodo)
        now = 2_000L
        repository.addFavorite(thylacine)

        assertEquals(listOf(thylacine, dodo), repository.observeFavorites().first())
        assertEquals(setOf(dodo.id, thylacine.id), repository.observeFavoriteIds().first())
    }

    @Test
    fun addingAnExistingFavoriteKeepsItsOriginalSaveDate() = runBlocking {
        var now = 1_000L
        val dao = FakeExtinctAnimalsFavoriteDao()
        val repository = ExtinctAnimalsFavoritesRepository(dao) { now }
        repository.addFavorite(dodo)
        now = 5_000L
        repository.addFavorite(dodo)

        assertEquals(1_000L, dao.rows.value.getValue(dodo.id).savedAt)
    }

    @Test
    fun toggleAddsThenRemoves() = runBlocking {
        val repository = ExtinctAnimalsFavoritesRepository(FakeExtinctAnimalsFavoriteDao())

        assertTrue(repository.toggleFavorite(dodo))
        assertEquals(setOf(dodo.id), repository.observeFavoriteIds().first())

        assertFalse(repository.toggleFavorite(dodo))
        assertTrue(repository.observeFavoriteIds().first().isEmpty())
    }

    @Test
    fun rapidTogglesEndInAConsistentState() = runBlocking {
        val repository = ExtinctAnimalsFavoritesRepository(FakeExtinctAnimalsFavoriteDao())
        repeat(5) { repository.toggleFavorite(dodo) }
        assertEquals(setOf(dodo.id), repository.observeFavoriteIds().first())
        repeat(4) { repository.toggleFavorite(dodo) }
        assertEquals(setOf(dodo.id), repository.observeFavoriteIds().first())
    }

    @Test
    fun removeOnlyDeletesTheRequestedAnimal() = runBlocking {
        val repository = ExtinctAnimalsFavoritesRepository(FakeExtinctAnimalsFavoriteDao())
        repository.addFavorite(dodo)
        repository.addFavorite(thylacine)

        repository.removeFavorite(dodo.id)

        assertEquals(listOf(thylacine), repository.observeFavorites().first())
    }
}
