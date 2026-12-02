package com.example.practicaapis.data

import com.example.practicaapis.data.local.catFacts.CatCacheDao
import com.example.practicaapis.data.mappers.toCacheEntity
import com.example.practicaapis.data.mappers.toCatBreed
import com.example.practicaapis.data.remote.RetrofitClient
import com.example.practicaapis.data.remote.catFacts.CatApiService
import com.example.practicaapis.data.remote.catFacts.CatFactDto
import com.example.practicaapis.data.remote.catFacts.CatFactsResponse
import com.example.practicaapis.data.remote.catFacts.catFacts
import com.example.practicaapis.model.CatBreed
import com.example.practicaapis.model.catBreedKey
import com.example.practicaapis.util.Resultado
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException

data class CatSyncResult(val itemCount: Int, val syncedAt: Long)

class CatRepository(
    private val cacheDao: CatCacheDao,
    private val apiService: CatApiService = RetrofitClient.catApiService,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val syncMutex = Mutex()

    fun observeCatalog(): Flow<List<CatBreed>> =
        cacheDao.observeCatalog().map { rows -> rows.map { it.toCatBreed() } }

    suspend fun getCachedCatalog(): List<CatBreed> = cacheDao.getCatalog().map { it.toCatBreed() }

    suspend fun getCachedBreed(key: String): CatBreed? = cacheDao.getBreed(key)?.toCatBreed()

    suspend fun isCatalogSynced(): Boolean = cacheDao.getCatalogState()?.fullySynced == true

    suspend fun getCatalog(): Resultado<CatSyncResult> = syncMutex.withLock {
        try {
            val downloaded = mutableListOf<CatBreed>()
            var page = 1
            var hasNext: Boolean
            do {
                currentCoroutineContext().ensureActive()
                val response = apiService.getCatBreeds(limit = PAGE_SIZE, page = page)
                check(response.current_page == page) { "Unexpected Cat Facts page." }
                response.last_page?.let { check(it >= page) { "Invalid Cat Facts pagination." } }
                downloaded += response.data.map { row ->
                    checkNotNull(row.toCatBreed()) { "A breed is missing its name." }
                }
                hasNext = response.last_page?.let { page < it } ?: (response.next_page_url != null)
                page++
            } while (hasNext)

            val catalog = downloaded.distinctBy { catBreedKey(it.name) }
            val syncedAt = clock()
            cacheDao.replaceCatalog(catalog.mapIndexed { index, breed -> breed.toCacheEntity(index) }, syncedAt)
            Resultado.Exito(CatSyncResult(catalog.size, syncedAt))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: HttpException) {
            Resultado.Error("Cat Facts returned HTTP ${error.code()}.")
        } catch (_: IOException) {
            Resultado.Error("Could not reach Cat Facts. Your saved catalog is still available.")
        } catch (_: Exception) {
            Resultado.Error("Could not update the Cat Facts breed catalog.")
        }
    }

    suspend fun getCatBreeds(limit: Int? = null): catFacts = apiService.getCatBreeds(limit = limit)

    suspend fun getRandomCatFact(maxLength: Int? = null): CatFactDto =
        apiService.getRandomCatFact(maxLength = maxLength)

    suspend fun getCatFacts(limit: Int? = null, maxLength: Int? = null): CatFactsResponse =
        apiService.getCatFacts(limit = limit, maxLength = maxLength)

    private companion object { const val PAGE_SIZE = 50 }
}
