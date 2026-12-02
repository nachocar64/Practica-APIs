package com.example.practicaapis.data.local.catFacts

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CatFavoriteEntity::class, CatCacheEntity::class, CatCatalogStateEntity::class],
    version = 2,
    exportSchema = true
)
abstract class CatDatabase : RoomDatabase() {
    abstract fun favoriteDao(): CatFavoriteDao
    abstract fun cacheDao(): CatCacheDao

    companion object {
        const val DATABASE_NAME = "cat_facts.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cat_facts_cache` (" +
                        "`key` TEXT NOT NULL, `name` TEXT NOT NULL, `country` TEXT, " +
                        "`origin` TEXT, `coat` TEXT, `pattern` TEXT, `position` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`key`))"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_cat_facts_cache_position` " +
                        "ON `cat_facts_cache` (`position`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cat_facts_catalog_state` (" +
                        "`id` INTEGER NOT NULL, `fullySynced` INTEGER NOT NULL, " +
                        "`syncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        @Volatile
        private var instance: CatDatabase? = null

        fun getInstance(context: Context): CatDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                CatDatabase::class.java,
                DATABASE_NAME
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}
