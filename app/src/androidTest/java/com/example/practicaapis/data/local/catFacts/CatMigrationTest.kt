package com.example.practicaapis.data.local.catFacts

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatMigrationTest {
    private val testDb = "cat-facts-migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(), CatDatabase::class.java
    )

    @After fun deleteDatabase() {
        ApplicationProvider.getApplicationContext<Context>().deleteDatabase(testDb)
    }

    @Test
    fun migrationKeepsFavoritesAndCreatesUnsynchronizedCache() {
        helper.createDatabase(testDb, 1).apply {
            val values = ContentValues().apply {
                put("key", "laperm")
                put("name", "LaPerm")
                putNull("country")
                put("origin", "Mutation")
                putNull("coat")
                put("pattern", "Rex")
                put("savedAt", 99L)
            }
            insert("cat_facts_favorites", SQLiteDatabase.CONFLICT_ABORT, values)
            close()
        }

        helper.runMigrationsAndValidate(testDb, 2, true, CatDatabase.MIGRATION_1_2).apply {
            query("SELECT name, country, savedAt FROM cat_facts_favorites WHERE `key` = 'laperm'").use {
                assertEquals(1, it.count)
                it.moveToFirst()
                assertEquals("LaPerm", it.getString(0))
                assertEquals(true, it.isNull(1))
                assertEquals(99L, it.getLong(2))
            }
            query("SELECT * FROM cat_facts_cache").use { assertFalse(it.moveToFirst()) }
            query("SELECT * FROM cat_facts_catalog_state").use { assertFalse(it.moveToFirst()) }
            close()
        }
    }
}
