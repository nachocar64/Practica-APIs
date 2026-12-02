package com.example.practicaapis.data.local.mlp

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MlpFavoriteEntity::class,
        MlpCacheEntity::class,
        MlpCatalogEntryEntity::class,
        MlpCatalogStateEntity::class,
        MlpSearchQueryEntity::class,
        MlpSearchEntryEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(MlpTypeConverters::class)
abstract class MlpDatabase : RoomDatabase() {
    abstract fun mlpFavoriteDao(): MlpFavoriteDao
    abstract fun mlpCacheDao(): MlpCacheDao

    companion object {
        @Volatile
        private var INSTANCE: MlpDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mlp_cache` (
                        `id` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `alias` TEXT,
                        `images` TEXT NOT NULL,
                        `species` TEXT NOT NULL,
                        `occupation` TEXT,
                        `residence` TEXT,
                        `sex` TEXT,
                        `url` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mlp_catalog_entries` (
                        `ponyId` INTEGER NOT NULL,
                        `position` INTEGER NOT NULL,
                        PRIMARY KEY(`ponyId`),
                        FOREIGN KEY(`ponyId`) REFERENCES `mlp_cache`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_mlp_catalog_entries_position`
                    ON `mlp_catalog_entries` (`position`)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mlp_catalog_state` (
                        `id` INTEGER NOT NULL,
                        `nextOffset` INTEGER NOT NULL,
                        `hasMore` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mlp_search_queries` (
                        `normalizedQuery` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`normalizedQuery`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mlp_search_entries` (
                        `normalizedQuery` TEXT NOT NULL,
                        `ponyId` INTEGER NOT NULL,
                        `position` INTEGER NOT NULL,
                        PRIMARY KEY(`normalizedQuery`, `ponyId`),
                        FOREIGN KEY(`normalizedQuery`) REFERENCES `mlp_search_queries`(`normalizedQuery`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`ponyId`) REFERENCES `mlp_cache`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_mlp_search_entries_ponyId`
                    ON `mlp_search_entries` (`ponyId`)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_mlp_search_entries_normalizedQuery_position`
                    ON `mlp_search_entries` (`normalizedQuery`, `position`)
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MlpDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MlpDatabase::class.java,
                    "mlp.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
