package com.example.practicaapis.data.local.catFacts

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatCacheDaoTest {
    private lateinit var database: CatDatabase

    @Before fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), CatDatabase::class.java
        ).build()
    }

    @After fun closeDatabase() = database.close()

    @Test
    fun replacementIsOrderedCompleteAndIndependentFromFavorites() = runBlocking {
        val favorite = CatFavoriteEntity("saved", "Saved", null, null, null, null, 1L)
        database.favoriteDao().upsertFavorite(favorite)
        database.cacheDao().replaceCatalog(
            listOf(
                CatCacheEntity("second", "Second", null, null, null, null, 1),
                CatCacheEntity("first", "First", "Country", null, "Short", null, 0)
            ),
            50L
        )

        assertEquals(listOf("first", "second"), database.cacheDao().observeCatalog().first().map { it.key })
        assertNull(database.cacheDao().getBreed("second")?.country)
        assertTrue(database.cacheDao().getCatalogState()?.fullySynced == true)
        assertEquals(50L, database.cacheDao().getCatalogState()?.syncedAt)
        assertEquals(favorite, database.favoriteDao().getFavorite("saved"))

        database.cacheDao().replaceCatalog(emptyList(), 60L)
        assertTrue(database.cacheDao().getCatalog().isEmpty())
        assertEquals(favorite, database.favoriteDao().getFavorite("saved"))
    }
}
