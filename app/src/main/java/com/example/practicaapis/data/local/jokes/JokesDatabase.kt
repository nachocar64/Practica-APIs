package com.example.practicaapis.data.local.jokes

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [JokesFavoriteEntity::class], version = 1, exportSchema = false)
abstract class JokesDatabase : RoomDatabase() {
    abstract fun jokesFavoriteDao(): JokesFavoriteDao

    companion object {
        @Volatile
        private var INSTANCE: JokesDatabase? = null

        fun getInstance(context: Context): JokesDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    JokesDatabase::class.java,
                    "jokes.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
