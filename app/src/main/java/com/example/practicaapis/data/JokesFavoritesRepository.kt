package com.example.practicaapis.data

import com.example.practicaapis.data.local.jokes.JokesFavoriteDao
import com.example.practicaapis.data.mappers.toDomain
import com.example.practicaapis.data.mappers.toEntity
import com.example.practicaapis.model.Joke
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class JokesFavoritesRepository(
    private val dao: JokesFavoriteDao
) {
    private val toggleMutex = Mutex()

    fun getFavorites(): Flow<List<Joke>> {
        return dao.getAllFavorites().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getFavoriteIds(): Flow<Set<Int>> {
        return dao.getFavoriteIds().map { list -> list.toSet() }
    }

    suspend fun addFavorite(joke: Joke) {
        dao.insertFavorite(joke.toEntity())
    }

    suspend fun removeFavorite(id: Int) {
        dao.deleteFavoriteById(id)
    }

    suspend fun toggleFavorite(joke: Joke) = toggleMutex.withLock {
        if (dao.isFavorite(joke.id)) {
            dao.deleteFavoriteById(joke.id)
        } else {
            dao.insertFavorite(joke.toEntity())
        }
    }
}
