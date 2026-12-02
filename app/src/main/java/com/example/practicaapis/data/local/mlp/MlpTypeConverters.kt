package com.example.practicaapis.data.local.mlp

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class MlpTypeConverters {
    @TypeConverter
    fun fromStringList(value: List<String>?): String =
        gson.toJson(value.orEmpty())

    @TypeConverter
    fun toStringList(value: String?): List<String> {
        if (value.isNullOrBlank()) return emptyList()
        return gson.fromJson<List<String>?>(value, listType).orEmpty()
    }

    private companion object {
        val gson = Gson()
        val listType = object : TypeToken<List<String>>() {}.type
    }
}
