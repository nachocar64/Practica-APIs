package com.example.practicaapis

import com.example.practicaapis.data.JokesFavoritesRepository
import com.example.practicaapis.data.JokesRepository
import com.example.practicaapis.data.local.jokes.JokesCacheDao
import com.example.practicaapis.data.local.jokes.JokesCacheEntity
import com.example.practicaapis.data.local.jokes.JokesFavoriteDao
import com.example.practicaapis.data.local.jokes.JokesFavoriteEntity
import com.example.practicaapis.data.mappers.toCacheEntity
import com.example.practicaapis.data.mappers.toDomain
import com.example.practicaapis.data.mappers.toEntity
import com.example.practicaapis.data.remote.jokes.Flags
import com.example.practicaapis.data.remote.jokes.JokeResponse
import com.example.practicaapis.data.remote.jokes.JokesApiService
import com.example.practicaapis.model.Joke
import com.example.practicaapis.model.JokeCategory
import com.example.practicaapis.ui.jokes.JokesUiState
import com.example.practicaapis.util.Resultado
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

private class FakeJokesFavoriteDao : JokesFavoriteDao {
    private val favorites = MutableStateFlow<Map<Int, JokesFavoriteEntity>>(emptyMap())

    override fun getAllFavorites(): Flow<List<JokesFavoriteEntity>> = favorites.map { map ->
        map.values.sortedByDescending { it.savedAt }
    }

    override fun getFavoriteIds(): Flow<List<Int>> = favorites.map { map ->
        map.keys.toList()
    }

    override suspend fun getFavoriteById(id: Int): JokesFavoriteEntity? = favorites.value[id]

    override suspend fun insertFavorite(entity: JokesFavoriteEntity) {
        favorites.update { it + (entity.id to entity) }
    }

    override suspend fun deleteFavoriteById(id: Int) {
        favorites.update { it - id }
    }

    override suspend fun deleteFavorite(entity: JokesFavoriteEntity) {
        favorites.update { it - entity.id }
    }

    override suspend fun isFavorite(id: Int): Boolean = favorites.value.containsKey(id)
}

private class FakeJokesCacheDao : JokesCacheDao {
    private val cacheMap = MutableStateFlow<Map<String, JokesCacheEntity>>(emptyMap())

    override fun observeJokeForCategory(category: String): Flow<JokesCacheEntity?> {
        return cacheMap.map { it[category] }
    }

    override suspend fun getJokeForCategory(category: String): JokesCacheEntity? {
        return cacheMap.value[category]
    }

    override suspend fun insertCache(entity: JokesCacheEntity) {
        cacheMap.update { it + (entity.requestedCategory to entity) }
    }

    override suspend fun clearCache() {
        cacheMap.value = emptyMap()
    }
}

class JokesUnitTest {

    @Test
    fun mapper_convertsSingleJoke_successfully() {
        val dto = JokeResponse(
            category = "Programming",
            type = "single",
            joke = "A SQL query walks into a bar...",
            flags = Flags(),
            id = 42,
            safe = true,
            lang = "en",
            error = false
        )
        val domain = dto.toDomain()
        assertTrue(domain is Joke.Single)
        val single = domain as Joke.Single
        assertEquals(42, single.id)
        assertEquals("Programming", single.category)
        assertEquals("A SQL query walks into a bar...", single.text)
    }

    @Test
    fun mapper_convertsTwoPartJoke_successfully() {
        val dto = JokeResponse(
            category = "Miscellaneous",
            type = "twopart",
            setup = "Why don't scientists trust atoms?",
            delivery = "Because they make up everything!",
            flags = Flags(),
            id = 101,
            safe = true,
            lang = "en",
            error = false
        )
        val domain = dto.toDomain()
        assertTrue(domain is Joke.TwoPart)
        val twoPart = domain as Joke.TwoPart
        assertEquals(101, twoPart.id)
        assertEquals("Why don't scientists trust atoms?", twoPart.setup)
        assertEquals("Because they make up everything!", twoPart.delivery)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mapper_rejectsUnsafeJoke() {
        val dto = JokeResponse(
            category = "Dark",
            type = "single",
            joke = "Unsafe joke",
            flags = Flags(),
            id = 1,
            safe = false,
            lang = "en",
            error = false
        )
        dto.toDomain()
    }

    @Test(expected = IllegalArgumentException::class)
    fun mapper_rejectsBlacklistedFlags() {
        val dto = JokeResponse(
            category = "Misc",
            type = "single",
            joke = "Bad joke",
            flags = Flags(nsfw = true),
            id = 1,
            safe = true,
            lang = "en",
            error = false
        )
        dto.toDomain()
    }

    @Test
    fun mapper_bidirectionalSingleJoke_preservesAllFields() {
        val singleJoke = Joke.Single(
            id = 7,
            category = "Programming",
            text = "There are 10 types of people in the world."
        )
        val entity = singleJoke.toEntity(savedAt = 123456789L)
        assertEquals(7, entity.id)
        assertEquals("Programming", entity.category)
        assertEquals("single", entity.type)
        assertEquals("There are 10 types of people in the world.", entity.text)
        assertNull(entity.setup)
        assertNull(entity.delivery)
        assertEquals(123456789L, entity.savedAt)

        val reconstructed = entity.toDomain()
        assertTrue(reconstructed is Joke.Single)
        assertEquals(singleJoke, reconstructed)
    }

    @Test
    fun mapper_bidirectionalTwoPartJoke_preservesAllFields() {
        val twoPartJoke = Joke.TwoPart(
            id = 8,
            category = "Misc",
            setup = "Knock knock.",
            delivery = "Who's there?"
        )
        val entity = twoPartJoke.toEntity(savedAt = 987654321L)
        assertEquals(8, entity.id)
        assertEquals("Misc", entity.category)
        assertEquals("twopart", entity.type)
        assertNull(entity.text)
        assertEquals("Knock knock.", entity.setup)
        assertEquals("Who's there?", entity.delivery)

        val reconstructed = entity.toDomain()
        assertTrue(reconstructed is Joke.TwoPart)
        assertEquals(twoPartJoke, reconstructed)
    }

    @Test
    fun mapper_cacheEntityBidirectionalMapping_preservesFields() {
        val singleJoke = Joke.Single(id = 55, category = "Programming", text = "Cache test joke")
        val cacheEntitySingle = singleJoke.toCacheEntity("Any", cachedAt = 9999L)

        assertEquals("Any", cacheEntitySingle.requestedCategory)
        assertEquals(55, cacheEntitySingle.id)
        assertEquals("Programming", cacheEntitySingle.category)
        assertEquals("single", cacheEntitySingle.type)
        assertEquals("Cache test joke", cacheEntitySingle.text)

        val domainSingle = cacheEntitySingle.toDomain()
        assertTrue(domainSingle is Joke.Single)
        assertEquals(singleJoke, domainSingle)

        val twoPartJoke = Joke.TwoPart(id = 56, category = "Misc", setup = "Cache Setup", delivery = "Cache Delivery")
        val cacheEntityTwoPart = twoPartJoke.toCacheEntity("Miscellaneous", cachedAt = 8888L)

        assertEquals("Miscellaneous", cacheEntityTwoPart.requestedCategory)
        assertEquals(56, cacheEntityTwoPart.id)
        assertEquals("Misc", cacheEntityTwoPart.category)
        assertEquals("twopart", cacheEntityTwoPart.type)
        assertEquals("Cache Setup", cacheEntityTwoPart.setup)
        assertEquals("Cache Delivery", cacheEntityTwoPart.delivery)

        val domainTwoPart = cacheEntityTwoPart.toDomain()
        assertTrue(domainTwoPart is Joke.TwoPart)
        assertEquals(twoPartJoke, domainTwoPart)
    }

    @Test
    fun favoritesRepository_addRemoveAndToggleOperations() = runBlocking {
        val dao = FakeJokesFavoriteDao()
        val repo = JokesFavoritesRepository(dao)

        val joke1 = Joke.Single(id = 1, category = "Programming", text = "Joke 1")
        val joke2 = Joke.TwoPart(id = 2, category = "Misc", setup = "Setup", delivery = "Delivery")

        assertTrue(repo.getFavoriteIds().first().isEmpty())

        repo.addFavorite(joke1)
        assertEquals(setOf(1), repo.getFavoriteIds().first())
        assertEquals(listOf(joke1), repo.getFavorites().first())

        repo.toggleFavorite(joke2)
        assertEquals(setOf(1, 2), repo.getFavoriteIds().first())

        repo.toggleFavorite(joke1)
        assertEquals(setOf(2), repo.getFavoriteIds().first())
        assertEquals(listOf(joke2), repo.getFavorites().first())

        repo.removeFavorite(2)
        assertTrue(repo.getFavoriteIds().first().isEmpty())
    }

    @Test
    fun repository_writesToCacheOnSuccess_andRetainsCacheOnError() = runBlocking {
        val cacheDao = FakeJokesCacheDao()
        var shouldFail = false
        val mockService = object : JokesApiService {
            override suspend fun obtenerChiste(
                categoria: String,
                blacklistFlags: String?,
                lang: String,
                safeMode: Boolean?
            ): JokeResponse {
                if (shouldFail) throw RuntimeException("Network Error")
                return JokeResponse(
                    category = "Programming",
                    type = "single",
                    joke = "Cached joke test",
                    flags = Flags(),
                    id = 77,
                    safe = true,
                    lang = "en",
                    error = false
                )
            }
        }

        val repository = JokesRepository(mockService, cacheDao)

        assertNull(repository.observeJokeForCategory(JokeCategory.PROGRAMMING).first())

        val result1 = repository.fetchAndCacheJoke(JokeCategory.PROGRAMMING)
        assertTrue(result1 is Resultado.Exito)

        val cachedJoke = repository.observeJokeForCategory(JokeCategory.PROGRAMMING).first()
        assertNotNull(cachedJoke)
        assertEquals("Cached joke test", (cachedJoke as Joke.Single).text)

        shouldFail = true
        val result2 = repository.fetchAndCacheJoke(JokeCategory.PROGRAMMING)
        assertTrue(result2 is Resultado.Error)

        val cachedAfterError = repository.observeJokeForCategory(JokeCategory.PROGRAMMING).first()
        assertNotNull(cachedAfterError)
        assertEquals("Cached joke test", (cachedAfterError as Joke.Single).text)
    }

    @Test
    fun repository_returnsSuccess_whenApiReturnsValidJoke() = runBlocking {
        val mockService = object : JokesApiService {
            override suspend fun obtenerChiste(
                categoria: String,
                blacklistFlags: String?,
                lang: String,
                safeMode: Boolean?
            ): JokeResponse {
                return JokeResponse(
                    category = categoria,
                    type = "single",
                    joke = "Valid test joke",
                    flags = Flags(),
                    id = 1,
                    safe = true,
                    lang = "en",
                    error = false
                )
            }
        }
        val repository = JokesRepository(mockService)
        val result = repository.getJoke(JokeCategory.PROGRAMMING)
        assertTrue(result is Resultado.Exito)
        val joke = (result as Resultado.Exito).datos
        assertEquals("Valid test joke", (joke as Joke.Single).text)
    }

    @Test
    fun repository_returnsError_whenApiFails() = runBlocking {
        val mockService = object : JokesApiService {
            override suspend fun obtenerChiste(
                categoria: String,
                blacklistFlags: String?,
                lang: String,
                safeMode: Boolean?
            ): JokeResponse {
                throw RuntimeException("Network Error")
            }
        }
        val repository = JokesRepository(mockService)
        val result = repository.getJoke(JokeCategory.ALL)
        assertTrue(result is Resultado.Error)
        assertEquals("Network Error", (result as Resultado.Error).mensaje)
    }

    @Test
    fun repositorySendsSafetyOptionsAndRejectsIncompleteSafetyMetadata() = runBlocking {
        var requested: HttpUrl? = null
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            requested = chain.request().url
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("""{"type":"single","joke":"Fixture","safe":true,"lang":"en"}""".toResponseBody())
                .build()
        }.build()
        val service = Retrofit.Builder()
            .baseUrl("https://example.test/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(JokesApiService::class.java)

        val result = JokesRepository(service).getJoke(JokeCategory.PROGRAMMING)
        val url = checkNotNull(requested)
        assertEquals("/joke/Programming", url.encodedPath)
        assertEquals("en", url.queryParameter("lang"))
        assertEquals("true", url.queryParameter("safe-mode"))
        assertEquals(
            setOf("nsfw", "religious", "political", "racist", "sexist", "explicit"),
            url.queryParameter("blacklistFlags").orEmpty().split(',').toSet()
        )
        assertTrue(result is Resultado.Error)
    }

    @Test
    fun uiState_managesPunchlineVisibilityAndCategoryAndFavorites() {
        val initialState = JokesUiState(
            joke = Joke.TwoPart(
                id = 99,
                category = "Misc",
                setup = "Setup text",
                delivery = "Delivery text"
            ),
            category = JokeCategory.ALL,
            isPunchlineVisible = false,
            favoriteIds = setOf(99),
            favoritesList = listOf(Joke.TwoPart(99, "Misc", "Setup text", "Delivery text")),
            showingFavorites = false
        )
        assertFalse(initialState.isPunchlineVisible)
        assertTrue(initialState.favoriteIds.contains(99))
        assertEquals(1, initialState.favoritesList.size)

        val updatedState = initialState.copy(isPunchlineVisible = true, showingFavorites = true)
        assertTrue(updatedState.isPunchlineVisible)
        assertTrue(updatedState.showingFavorites)

        val categoryChangedState = updatedState.copy(category = JokeCategory.PROGRAMMING, isPunchlineVisible = false)
        assertEquals(JokeCategory.PROGRAMMING, categoryChangedState.category)
        assertFalse(categoryChangedState.isPunchlineVisible)
    }
}
