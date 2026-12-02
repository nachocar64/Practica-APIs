package com.example.practicaapis.data.local.mlp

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
class MlpFavoriteDaoTest {

    private lateinit var database: MlpDatabase
    private lateinit var dao: MlpFavoriteDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MlpDatabase::class.java).build()
        dao = database.mlpFavoriteDao()
    }

    @After
    fun closeDb() {
        database.close()
    }

    @Test
    fun upsertAndReadFullFavoriteEntityWithLists() = runBlocking {
        val entity = MlpFavoriteEntity(
            id = 1,
            name = "Twilight Sparkle",
            alias = "Princess Twilight Sparkle",
            images = listOf(
                "https://example.test/a,b?size=large",
                "https://example.test/c\"d\".png"
            ),
            species = listOf("Alicorn", "Unicorn, former"),
            occupation = "Ruler of Equestria",
            residence = "Canterlot",
            sex = "Female",
            url = "https://mlp.fandom.com/wiki/Twilight_Sparkle",
            savedAt = 1000L
        )

        dao.upsertFavorite(entity)

        val loaded = dao.getFavoriteById(1)
        assertNotNull(loaded)
        assertEquals(entity, loaded)
        assertTrue(dao.isFavorite(1))

        val updated = entity.copy(occupation = "Princess of Friendship", savedAt = 2000L)
        dao.upsertFavorite(updated)

        val all = dao.getAllFavorites().first()
        assertEquals(1, all.size)
        assertEquals("Princess of Friendship", all.first().occupation)
    }

    @Test
    fun flowQueriesEmitOrderedFavoritesAndIds() = runBlocking {
        val older = MlpFavoriteEntity(
            id = 10,
            name = "Applejack",
            species = listOf("Earth"),
            savedAt = 1000L
        )
        val newer = MlpFavoriteEntity(
            id = 20,
            name = "Rainbow Dash",
            species = listOf("Pegasus"),
            savedAt = 3000L
        )

        dao.upsertFavorite(older)
        dao.upsertFavorite(newer)

        val favorites = dao.getAllFavorites().first()
        assertEquals(listOf(20, 10), favorites.map { it.id })

        val ids = dao.getFavoriteIds().first()
        assertEquals(setOf(10, 20), ids.toSet())
    }

    @Test
    fun deleteAndToggleWorkConsistently() = runBlocking {
        val entity = MlpFavoriteEntity(
            id = 7,
            name = "Rarity",
            species = listOf("Unicorn"),
            savedAt = 5000L
        )

        assertTrue(dao.toggleFavorite(entity))
        assertTrue(dao.isFavorite(7))

        assertFalse(dao.toggleFavorite(entity))
        assertFalse(dao.isFavorite(7))
        assertNull(dao.getFavoriteById(7))

        dao.upsertFavorite(entity)
        dao.deleteFavoriteById(7)
        assertFalse(dao.isFavorite(7))
    }
}
