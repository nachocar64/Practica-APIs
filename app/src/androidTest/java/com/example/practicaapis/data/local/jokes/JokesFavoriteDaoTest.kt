package com.example.practicaapis.data.local.jokes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JokesFavoriteDaoTest {

    private lateinit var database: JokesDatabase
    private lateinit var dao: JokesFavoriteDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, JokesDatabase::class.java).build()
        dao = database.jokesFavoriteDao()
    }

    @After
    fun closeDb() {
        database.close()
    }

    @Test
    fun insertAndReadFavoriteSingleJoke() = runBlocking {
        val entity = JokesFavoriteEntity(
            id = 42,
            category = "Programming",
            type = "single",
            text = "There are 10 types of people in the world.",
            savedAt = System.currentTimeMillis()
        )
        dao.insertFavorite(entity)

        val retrieved = dao.getFavoriteById(42)
        assertNotNull(retrieved)
        assertEquals(42, retrieved?.id)
        assertEquals("Programming", retrieved?.category)
        assertEquals("single", retrieved?.type)
        assertEquals("There are 10 types of people in the world.", retrieved?.text)
        assertTrue(dao.isFavorite(42))
    }

    @Test
    fun deleteFavoriteRemovesEntity() = runBlocking {
        val entity = JokesFavoriteEntity(
            id = 100,
            category = "Misc",
            type = "twopart",
            setup = "Setup text",
            delivery = "Delivery text",
            savedAt = System.currentTimeMillis()
        )
        dao.insertFavorite(entity)
        assertTrue(dao.isFavorite(100))

        dao.deleteFavoriteById(100)
        assertFalse(dao.isFavorite(100))
        assertNull(dao.getFavoriteById(100))
    }

    @Test
    fun flowQueriesEmitCorrectOrderedFavoritesAndIds() = runBlocking {
        val entity1 = JokesFavoriteEntity(
            id = 1,
            category = "Misc",
            type = "single",
            text = "First joke",
            savedAt = 1000L
        )
        val entity2 = JokesFavoriteEntity(
            id = 2,
            category = "Programming",
            type = "twopart",
            setup = "Second setup",
            delivery = "Second delivery",
            savedAt = 2000L
        )

        dao.insertFavorite(entity1)
        dao.insertFavorite(entity2)

        val favorites = dao.getAllFavorites().first()
        assertEquals(2, favorites.size)
        // Ordered by savedAt DESC
        assertEquals(2, favorites[0].id)
        assertEquals(1, favorites[1].id)

        val ids = dao.getFavoriteIds().first()
        assertEquals(setOf(1, 2), ids.toSet())
    }
}
