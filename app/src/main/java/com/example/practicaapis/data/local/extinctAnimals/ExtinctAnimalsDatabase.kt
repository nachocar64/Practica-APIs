package com.example.practicaapis.data.local.extinctAnimals

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Base de datos propia de Extinct Animals, independiente de las demás secciones.
 *
 * - v1: favoritos.
 * - v2: caché de descubrimientos y metadato del destacado. La tabla de favoritos no cambia.
 */
@Database(
    entities = [
        ExtinctAnimalsFavoriteEntity::class,
        ExtinctAnimalsCacheEntity::class,
        ExtinctAnimalsDiscoveryStateEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class ExtinctAnimalsDatabase : RoomDatabase() {
    abstract fun favoriteDao(): ExtinctAnimalsFavoriteDao
    abstract fun cacheDao(): ExtinctAnimalsCacheDao

    companion object {
        const val DATABASE_NAME = "extinct_animals.db"

        /** Migración no destructiva: solo crea tablas nuevas, nunca toca `extinct_animals_favorites`. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // SQL copiado de schemas/.../2.json para que el esquema coincida exactamente.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `extinct_animals_cache` (" +
                        "`id` TEXT NOT NULL, " +
                        "`binomialName` TEXT NOT NULL, " +
                        "`commonName` TEXT, " +
                        "`imageUrl` TEXT, " +
                        "`location` TEXT, " +
                        "`lastRecord` TEXT, " +
                        "`description` TEXT, " +
                        "`wikipediaUrl` TEXT, " +
                        "`discoveryOrder` INTEGER NOT NULL, " +
                        "`lastDiscoveredAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_extinct_animals_cache_discoveryOrder` " +
                        "ON `extinct_animals_cache` (`discoveryOrder`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `extinct_animals_discovery_state` (" +
                        "`slot` INTEGER NOT NULL, " +
                        "`featuredAnimalId` TEXT NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`slot`))"
                )
            }
        }

        @Volatile
        private var instance: ExtinctAnimalsDatabase? = null

        fun getInstance(context: Context): ExtinctAnimalsDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ExtinctAnimalsDatabase::class.java,
                    DATABASE_NAME
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
