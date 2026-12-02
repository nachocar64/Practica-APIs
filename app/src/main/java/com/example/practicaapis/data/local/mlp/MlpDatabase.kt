package com.example.practicaapis.data.local.mlp

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [MlpFavoriteEntity::class],
    version = 1,
    exportSchema = true
)
@TypeConverters(MlpTypeConverters::class)
abstract class MlpDatabase : RoomDatabase() {
    abstract fun mlpFavoriteDao(): MlpFavoriteDao

    companion object {
        @Volatile
        private var INSTANCE: MlpDatabase? = null

        fun getInstance(context: Context): MlpDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MlpDatabase::class.java,
                    "mlp.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
