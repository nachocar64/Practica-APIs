package com.example.practicaapis.data

import com.example.practicaapis.CurioApplication
import com.example.practicaapis.data.local.mlp.MlpCacheDao
import com.example.practicaapis.data.local.mlp.MlpDatabase
import com.example.practicaapis.data.mappers.toCacheEntity
import com.example.practicaapis.data.mappers.toPony
import com.example.practicaapis.data.remote.RetrofitClient
import com.example.practicaapis.data.remote.mlp.Data
import com.example.practicaapis.data.remote.mlp.MlpApiService
import com.example.practicaapis.data.remote.mlp.PonyResponse
import com.example.practicaapis.model.Pony
import com.example.practicaapis.util.Resultado
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException

private data class PonyPage(val ponies: List<Pony>, val receivedCount: Int)

internal data class CachedSearch(val ponies: List<Pony>, val isPartial: Boolean)

internal val defaultMlpRepository: MlpRepository by lazy {
    MlpRepository(MlpDatabase.getInstance(CurioApplication.instance).mlpCacheDao())
}

internal fun mlpQueryKey(query: String): String =
    query.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

internal class MlpRepository(
    private val cache: MlpCacheDao,
    private val api: MlpApiService = RetrofitClient.mlpApiService
) {
    private val catalogMutex = Mutex()

    fun observeCatalog() = combine(cache.observeCatalog(), cache.observeCatalogState()) { ponies, cursor ->
        ponies.map { it.toPony() } to cursor
    }

    suspend fun loadCatalogPage(limit: Int, onlyIfMissing: Boolean = false): Resultado<Unit> =
        catalogMutex.withLock {
            request {
                val cursor = cache.getCatalogState()
                if (cursor?.hasMore == false || (onlyIfMissing && cursor != null)) return@request
                val offset = cursor?.nextOffset ?: 0
                val page = api.obtenerPersonajes(limit, offset).toPage(allowDiscardedPage = true)
                cache.saveCatalogPage(
                    ponies = page.ponies.map { it.toCacheEntity() },
                    nextOffset = offset + page.receivedCount,
                    hasMore = page.receivedCount >= limit
                )
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeSearch(key: String) = cache.observeHasSearchQuery(key).flatMapLatest { saved ->
        val rows = if (saved) {
            cache.observeRemoteSearchResults(key)
        } else {
            val escaped = key.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
            cache.observeLocalSearchResults("%$escaped%", key)
        }
        rows.map { CachedSearch(it.map { entity -> entity.toPony() }, isPartial = !saved) }
    }

    suspend fun search(query: String): Resultado<Unit> {
        val key = mlpQueryKey(query)
        val result = request(onNotFound = { PonyPage(emptyList(), 0) }) {
            // Pony API accepts "+" in character paths but rejects encoded spaces.
            api.obtenerPersonaje(query.trim().replace(Regex("\\s+"), "+")).toPage()
        }
        return when (result) {
            is Resultado.Exito -> request {
                cache.saveSearchResults(key, result.datos.ponies.map { it.toCacheEntity() })
            }
            is Resultado.Error -> result
        }
    }

    fun observeDetail(id: Int) = cache.observePonyById(id).map { it?.toPony() }

    suspend fun loadDetail(id: Int, favorite: Pony?, refresh: Boolean): Resultado<Boolean> {
        val cached = cache.getPonyById(id)
        if (cached == null && favorite != null) cache.insertPonyIgnore(favorite.toCacheEntity())
        if (!refresh && (cached != null || favorite != null)) return Resultado.Exito(true)

        val result = request(onNotFound = { null }) {
            api.obtenerPersonaje(id.toString()).toPage().ponies.firstOrNull { it.id == id }
        }
        return when (result) {
            is Resultado.Exito -> request {
                result.datos?.let { cache.upsertPony(it.toCacheEntity()) }
                result.datos != null
            }
            is Resultado.Error -> result
        }
    }

    private suspend fun <T> request(
        onNotFound: (() -> T)? = null,
        load: suspend () -> T
    ): Resultado<T> = try {
        Resultado.Exito(load())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: HttpException) {
        if (error.code() == 404 && onNotFound != null) Resultado.Exito(onNotFound())
        else Resultado.Error("Pony API returned HTTP ${error.code()}.")
    } catch (_: Exception) {
        Resultado.Error("Could not read the Pony API response.")
    }
}

private fun PonyResponse.toPage(allowDiscardedPage: Boolean = false): PonyPage {
    check(status in 200..299)
    val rows: List<Data?>? = data
    val entries = checkNotNull(rows)
    val ponies = entries.mapNotNull { it?.toPony() }.distinctBy(Pony::id)
    check(allowDiscardedPage || entries.isEmpty() || ponies.isNotEmpty())
    return PonyPage(ponies, entries.size)
}
