package com.example.practicaapis.data.local.extinctAnimals

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExtinctAnimalsFavoriteDaoTest {

    private lateinit var database: ExtinctAnimalsDatabase
    private lateinit var dao: ExtinctAnimalsFavoriteDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ExtinctAnimalsDatabase::class.java).build()
        dao = database.favoriteDao()
    }

    @After
    fun closeDb() = database.close()

    @Test
    fun insertAndReadPreservesEveryFieldAndNulls() = runBlocking {
        val withNulls = favorite("thylacinus cynocephalus", savedAt = 10L).copy(
            binomialName = "Thylacinus Cynocephalus",
            commonName = null, imageUrl = null, location = null,
            lastRecord = null, description = null, wikipediaUrl = null
        )
        dao.insertFavorite(withNulls)
        assertEquals(withNulls, dao.getFavorite(withNulls.id))
    }

    @Test
    fun favoritesAreOrderedNewestFirstAndIdsAreObservable() = runBlocking {
        dao.insertFavorite(favorite("raphus cucullatus", savedAt = 1L))
        dao.insertFavorite(favorite("pinguinus impennis", savedAt = 3L))
        dao.insertFavorite(favorite("ectopistes migratorius", savedAt = 2L))

        assertEquals(
            listOf("pinguinus impennis", "ectopistes migratorius", "raphus cucullatus"),
            dao.observeFavorites().first().map { it.id }
        )
        assertEquals(
            setOf("raphus cucullatus", "pinguinus impennis", "ectopistes migratorius"),
            dao.observeFavoriteIds().first().toSet()
        )
    }

    @Test
    fun insertingAnExistingFavoriteKeepsTheOriginalRow() = runBlocking {
        dao.insertFavorite(favorite("raphus cucullatus", savedAt = 1L))
        dao.insertFavorite(favorite("raphus cucullatus", savedAt = 99L))
        assertEquals(1L, dao.getFavorite("raphus cucullatus")?.savedAt)
    }

    @Test
    fun toggleIsAtomicAndReversible() = runBlocking {
        val dodo = favorite("raphus cucullatus", savedAt = 1L)
        assertTrue(dao.toggleFavorite(dodo))
        assertEquals(dodo, dao.getFavorite(dodo.id))
        assertFalse(dao.toggleFavorite(dodo))
        assertNull(dao.getFavorite(dodo.id))
    }

    @Test
    fun deleteOnlyRemovesTheRequestedRow() = runBlocking {
        dao.insertFavorite(favorite("raphus cucullatus", savedAt = 1L))
        dao.insertFavorite(favorite("pinguinus impennis", savedAt = 2L))

        assertEquals(1, dao.deleteFavorite("raphus cucullatus"))
        assertEquals(0, dao.deleteFavorite("raphus cucullatus"))
        assertEquals(listOf("pinguinus impennis"), dao.observeFavoriteIds().first())
    }

    private fun favorite(id: String, savedAt: Long) = ExtinctAnimalsFavoriteEntity(
        id = id,
        binomialName = id.replaceFirstChar(Char::uppercase),
        commonName = "Common $id",
        imageUrl = "https://upload.wikimedia.org/$id.png",
        location = "Somewhere",
        lastRecord = "1900",
        description = "Description of $id",
        wikipediaUrl = "https://en.wikipedia.org/wiki/$id",
        savedAt = savedAt
    )
}
