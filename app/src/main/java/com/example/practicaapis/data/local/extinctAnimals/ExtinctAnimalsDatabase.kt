package com.example.practicaapis.data.local.extinctAnimals

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Base de datos propia de Extinct Animals, independiente de las demás secciones. */
@Database(
    entities = [ExtinctAnimalsFavoriteEntity::class],
    version = 1,
    exportSchema = true
)
abstract class ExtinctAnimalsDatabase : RoomDatabase() {
    abstract fun favoriteDao(): ExtinctAnimalsFavoriteDao

    companion object {
        const val DATABASE_NAME = "extinct_animals.db"

        @Volatile
        private var instance: ExtinctAnimalsDatabase? = null

        fun getInstance(context: Context): ExtinctAnimalsDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ExtinctAnimalsDatabase::class.java,
                    DATABASE_NAME
                ).build().also { instance = it }
            }
    }
}
