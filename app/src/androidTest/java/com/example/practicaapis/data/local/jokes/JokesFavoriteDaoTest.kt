package com.example.practicaapis.data.local.jokes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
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
    private lateinit var cacheDao: JokesCacheDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, JokesDatabase::class.java).build()
        dao = database.jokesFavoriteDao()
        cacheDao = database.jokesCacheDao()
    }

    @After
    fun closeDb() {
        database.close()
    }

    @Test
    fun insertAndReadFavoriteSingleJoke() {
        runBlocking {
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
    }

    @Test
    fun deleteFavoriteRemovesEntity() {
        runBlocking {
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
    }

    @Test
    fun flowQueriesEmitCorrectOrderedFavoritesAndIds() {
        runBlocking {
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

            assertEquals(2, favorites[0].id)
            assertEquals(1, favorites[1].id)

            val ids = dao.getFavoriteIds().first()
            assertEquals(setOf(1, 2), ids.toSet())
        }
    }

    @Test
    fun saveJokeCacheSavesBothRequestedAndSpecificCategory() {
        runBlocking {
            val cacheEntity = JokesCacheEntity(
                requestedCategory = "Any",
                id = 88,
                category = "Programming",
                type = "single",
                text = "Cached joke text",
                cachedAt = 5000L
            )

            cacheDao.saveJokeCache("Any", cacheEntity)

            val anyResult = cacheDao.getJokeForCategory("Any")
            assertNotNull(anyResult)
            assertEquals(88, anyResult?.id)

            val progResult = cacheDao.getJokeForCategory("Programming")
            assertNotNull(progResult)
            assertEquals(88, progResult?.id)
            assertEquals("Programming", progResult?.requestedCategory)
        }
    }

    @Test
    fun migrate1To2PreservesFavoritesAndCreatesCacheTable() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val dbName = "test_migration_direct.db"
            context.deleteDatabase(dbName)

            // Step 1: Create v1 DB with SQLite directly
            val dbHelper = object : SQLiteOpenHelper(context, dbName, null, 1) {
                override fun onCreate(db: SQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `jokes_favorites` (`id` INTEGER NOT NULL, `category` TEXT NOT NULL, `type` TEXT NOT NULL, `text` TEXT, `setup` TEXT, `delivery` TEXT, `savedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                    )
                    db.execSQL(
                        "INSERT INTO jokes_favorites (id, category, type, text, setup, delivery, savedAt) " +
                        "VALUES (10, 'Programming', 'single', 'V1 Favorite Joke', NULL, NULL, 12345)"
                    )
                }
                override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }
            val sqliteDb = dbHelper.writableDatabase
            sqliteDb.close()

            // Step 2: Open with Room v2 using MIGRATION_1_2
            val roomDb = Room.databaseBuilder(context, JokesDatabase::class.java, dbName)
                .addMigrations(JokesDatabase.MIGRATION_1_2)
                .build()

            // Step 3: Verify existing favorite is preserved
            val favDao = roomDb.jokesFavoriteDao()
            val fav = favDao.getFavoriteById(10)
            assertNotNull(fav)
            assertEquals("V1 Favorite Joke", fav?.text)

            // Step 4: Verify cache table works
            val testCacheDao = roomDb.jokesCacheDao()
            testCacheDao.insertCache(
                JokesCacheEntity(
                    requestedCategory = "Any",
                    id = 99,
                    category = "Misc",
                    type = "single",
                    text = "Cached Joke V2"
                )
            )
            val cached = testCacheDao.getJokeForCategory("Any")
            assertNotNull(cached)
            assertEquals(99, cached?.id)

            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
