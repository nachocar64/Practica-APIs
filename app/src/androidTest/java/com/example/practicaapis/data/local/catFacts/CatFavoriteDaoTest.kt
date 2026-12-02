package com.example.practicaapis.data.local.catFacts

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
class CatFavoriteDaoTest {
    private lateinit var database: CatDatabase
    private lateinit var dao: CatFavoriteDao

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), CatDatabase::class.java
        ).build()
        dao = database.favoriteDao()
    }

    @After fun closeDatabase() = database.close()

    @Test
    fun insertUpdateObserveDeleteAndToggle() = runBlocking {
        val first = CatFavoriteEntity("laperm", "LaPerm", null, "Mutation", null, "Rex", 10L)
        val second = CatFavoriteEntity("abyssinian", "Abyssinian", "Ethiopia", null, "Short", null, 20L)
        dao.upsertFavorite(first)
        dao.upsertFavorite(first.copy(name = "LAPERM"))
        dao.upsertFavorite(second)

        assertEquals(listOf("abyssinian", "laperm"), dao.observeFavorites().first().map { it.key })
        assertEquals(2, dao.observeFavoriteKeys().first().size)
        assertNull(dao.getFavorite("laperm")?.country)
        assertFalse(dao.toggleFavorite(first))
        assertTrue(dao.toggleFavorite(first))
        assertEquals(2, dao.observeFavorites().first().size)
        assertEquals(1, dao.deleteFavorite("laperm"))
        assertNull(dao.getFavorite("laperm"))
    }

    @Test
    fun twoRapidTogglesReturnToTheOriginalState() = runBlocking {
        val favorite = CatFavoriteEntity("laperm", "LaPerm", null, null, null, null, 1L)
        coroutineScope { listOf(async { dao.toggleFavorite(favorite) }, async { dao.toggleFavorite(favorite) }).awaitAll() }
        assertTrue(dao.observeFavorites().first().isEmpty())
    }
}
