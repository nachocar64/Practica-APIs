package com.example.practicaapis.data

import com.example.practicaapis.data.local.jokes.JokesCacheDao
import com.example.practicaapis.data.mappers.toCacheEntity
import com.example.practicaapis.data.mappers.toDomain
import com.example.practicaapis.data.remote.RetrofitClient
import com.example.practicaapis.data.remote.jokes.JokesApiService
import com.example.practicaapis.model.Joke
import com.example.practicaapis.model.JokeCategory
import com.example.practicaapis.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class JokesRepository(
    private val apiService: JokesApiService = RetrofitClient.jokesApiService,
    private val cacheDao: JokesCacheDao? = null,
) {
    fun observeJokeForCategory(category: JokeCategory): Flow<Joke?> {
        val dao = cacheDao ?: return flowOf(null)
        return dao.observeJokeForCategory(category.apiName).map { entity ->
            entity?.toDomain()
        }
    }

    suspend fun fetchAndCacheJoke(category: JokeCategory): Resultado<Joke> = try {
        val blacklistFlags = "nsfw,religious,political,racist,sexist,explicit"
        val response = apiService.obtenerChiste(
            categoria = category.apiName,
            blacklistFlags = blacklistFlags,
            lang = "en",
            safeMode = true
        )
        val joke = response.toDomain()
        cacheDao?.saveJokeCache(category.apiName, joke.toCacheEntity(category.apiName))
        Resultado.Exito(joke)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resultado.Error(e.message ?: "Couldn't load joke. Try again.")
    }

    suspend fun getJoke(category: JokeCategory): Resultado<Joke> {
        return fetchAndCacheJoke(category)
    }
}
