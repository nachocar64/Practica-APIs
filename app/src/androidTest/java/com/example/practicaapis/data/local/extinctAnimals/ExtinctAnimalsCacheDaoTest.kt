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
class ExtinctAnimalsCacheDaoTest {

    private lateinit var database: ExtinctAnimalsDatabase
    private lateinit var cacheDao: ExtinctAnimalsCacheDao
    private lateinit var favoriteDao: ExtinctAnimalsFavoriteDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ExtinctAnimalsDatabase::class.java).build()
        cacheDao = database.cacheDao()
        favoriteDao = database.favoriteDao()
    }

    @After
    fun closeDb() = database.close()

    @Test
    fun emptyCacheHasNoFeaturedAnimal() = runBlocking {
        assertFalse(cacheDao.hasFeatured())
        assertNull(cacheDao.observeFeatured().first())
        assertTrue(cacheDao.observeCollection().first().isEmpty())
    }

    @Test
    fun saveDiscoveryStoresAnimalAndFeaturedAtomically() = runBlocking {
        cacheDao.saveDiscovery(animal("raphus cucullatus", discoveredAt = 10L))

        assertTrue(cacheDao.hasFeatured())
        val featured = cacheDao.observeFeatured().first()
        assertEquals("raphus cucullatus", featured?.id)
        assertEquals(1L, featured?.discoveryOrder)
        assertEquals(10L, featured?.lastDiscoveredAt)
    }

    @Test
    fun nullFieldsSurviveTheRoundTrip() = runBlocking {
        val withNulls = animal("thylacinus cynocephalus", discoveredAt = 1L).copy(
            commonName = null, imageUrl = null, location = null,
            lastRecord = null, description = null, wikipediaUrl = null
        )
        cacheDao.saveDiscovery(withNulls)
        assertEquals(withNulls.copy(discoveryOrder = 1L), cacheDao.observeFeatured().first())
    }

    @Test
    fun rediscoveryUpdatesWithoutDuplicatingAndKeepsOrder() = runBlocking {
        cacheDao.saveDiscovery(animal("raphus cucullatus", discoveredAt = 1L))
        cacheDao.saveDiscovery(animal("pinguinus impennis", discoveredAt = 2L))
        cacheDao.saveDiscovery(animal("raphus cucullatus", discoveredAt = 3L).copy(location = "Updated"))

        val collection = cacheDao.observeCollection().first()
        assertEquals(listOf("pinguinus impennis", "raphus cucullatus"), collection.map { it.id })
        assertEquals(listOf(2L, 1L), collection.map { it.discoveryOrder })

        val featured = cacheDao.observeFeatured().first()
        assertEquals("raphus cucullatus", featured?.id)
        assertEquals("Updated", featured?.location)
        assertEquals(3L, featured?.lastDiscoveredAt)
    }

    @Test
    fun cacheWritesNeverTouchFavorites() = runBlocking {
        val favorite = ExtinctAnimalsFavoriteEntity(
            id = "raphus cucullatus", binomialName = "Raphus cucullatus", commonName = "Dodo",
            imageUrl = null, location = "Mauritius", lastRecord = "1662", description = null,
            wikipediaUrl = null, savedAt = 5L
        )
        favoriteDao.insertFavorite(favorite)

        cacheDao.saveDiscovery(animal("raphus cucullatus", discoveredAt = 9L).copy(location = "Elsewhere"))
        cacheDao.saveDiscovery(animal("pinguinus impennis", discoveredAt = 10L))

        assertEquals(listOf(favorite), favoriteDao.observeFavorites().first())
    }

    private fun animal(id: String, discoveredAt: Long) = ExtinctAnimalsCacheEntity(
        id = id,
        binomialName = id.replaceFirstChar(Char::uppercase),
        commonName = "Common $id",
        imageUrl = "https://upload.wikimedia.org/$id.png",
        location = "Somewhere",
        lastRecord = "1900",
        description = "Description of $id",
        wikipediaUrl = "https://en.wikipedia.org/wiki/$id",
        discoveryOrder = 0,
        lastDiscoveredAt = discoveredAt
    )
}
