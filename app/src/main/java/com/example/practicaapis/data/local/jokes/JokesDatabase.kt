package com.example.practicaapis.data.local.jokes

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [JokesFavoriteEntity::class, JokesCacheEntity::class],
    version = 2,
    exportSchema = true
)
abstract class JokesDatabase : RoomDatabase() {
    abstract fun jokesFavoriteDao(): JokesFavoriteDao
    abstract fun jokesCacheDao(): JokesCacheDao

    companion object {
        @Volatile
        private var INSTANCE: JokesDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `jokes_cache` (
                        `requestedCategory` TEXT NOT NULL,
                        `id` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `text` TEXT,
                        `setup` TEXT,
                        `delivery` TEXT,
                        `cachedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`requestedCategory`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): JokesDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    JokesDatabase::class.java,
                    "jokes.db"
                )
                .addMigrations(MIGRATION_1_2)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
