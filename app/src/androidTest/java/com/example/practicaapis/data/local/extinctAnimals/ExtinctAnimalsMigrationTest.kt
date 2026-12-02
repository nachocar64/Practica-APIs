package com.example.practicaapis.data.local.extinctAnimals

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Migración 1→2 sobre una base en disco creada con el esquema exportado v1 (schemas/.../1.json).
 * `runMigrationsAndValidate` compara el resultado con 2.json: tablas, columnas, nulabilidad,
 * claves e índices deben coincidir exactamente.
 */
@RunWith(AndroidJUnit4::class)
class ExtinctAnimalsMigrationTest {

    private val testDb = "extinct-animals-migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ExtinctAnimalsDatabase::class.java
    )

    @After
    fun deleteDb() {
        ApplicationProvider.getApplicationContext<Context>().deleteDatabase(testDb)
    }

    @Test
    fun migrate1To2KeepsFavoritesAndMatchesTheExportedSchema() {
        helper.createDatabase(testDb, 1).apply {
            insertFavorite("raphus cucullatus", "Raphus cucullatus", commonName = "Dodo", savedAt = 100L)
            insertFavorite("thylacinus cynocephalus", "Thylacinus cynocephalus", commonName = null, savedAt = 200L)
            close()
        }

        helper.runMigrationsAndValidate(testDb, 2, true, ExtinctAnimalsDatabase.MIGRATION_1_2).apply {
            query("SELECT id, binomialName, commonName, savedAt FROM extinct_animals_favorites ORDER BY savedAt").use {
                assertEquals(2, it.count)
                it.moveToFirst()
                assertEquals("raphus cucullatus", it.getString(0))
                assertEquals("Raphus cucullatus", it.getString(1))
                assertEquals("Dodo", it.getString(2))
                assertEquals(100L, it.getLong(3))
                it.moveToNext()
                assertEquals("thylacinus cynocephalus", it.getString(0))
                assertEquals(true, it.isNull(2))
            }
            query("SELECT COUNT(*) FROM extinct_animals_cache").use {
                it.moveToFirst()
                assertEquals(0, it.getInt(0))
            }
            close()
        }
    }

    @Test
    fun migratedDatabaseWorksWithRoomDaos() = runBlocking {
        helper.createDatabase(testDb, 1).apply {
            insertFavorite("raphus cucullatus", "Raphus cucullatus", commonName = "Dodo", savedAt = 100L)
            close()
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.databaseBuilder(context, ExtinctAnimalsDatabase::class.java, testDb)
            .addMigrations(ExtinctAnimalsDatabase.MIGRATION_1_2)
            .build()
        try {
            val favorites = database.favoriteDao().observeFavorites().first()
            assertEquals(listOf("raphus cucullatus"), favorites.map { it.id })
            assertNull(database.cacheDao().observeFeatured().first())

            database.cacheDao().saveDiscovery(
                ExtinctAnimalsCacheEntity(
                    id = "pinguinus impennis", binomialName = "Pinguinus impennis", commonName = "Great auk",
                    imageUrl = null, location = null, lastRecord = "1844", description = null,
                    wikipediaUrl = null, discoveryOrder = 0, lastDiscoveredAt = 1L
                )
            )
            assertEquals("pinguinus impennis", database.cacheDao().observeFeatured().first()?.id)
            assertEquals(1, database.favoriteDao().observeFavorites().first().size)
        } finally {
            database.close()
        }
    }

    private fun androidx.sqlite.db.SupportSQLiteDatabase.insertFavorite(
        id: String,
        binomialName: String,
        commonName: String?,
        savedAt: Long
    ) {
        val values = ContentValues().apply {
            put("id", id)
            put("binomialName", binomialName)
            put("commonName", commonName)
            putNull("imageUrl")
            put("location", "Somewhere")
            put("lastRecord", "1900")
            putNull("description")
            putNull("wikipediaUrl")
            put("savedAt", savedAt)
        }
        insert("extinct_animals_favorites", SQLiteDatabase.CONFLICT_ABORT, values)
    }
}
