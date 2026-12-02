package com.example.practicaapis.ui.catFacts

import com.example.practicaapis.data.CatRepository
import com.example.practicaapis.data.FakeCatCacheDao
import com.example.practicaapis.data.remote.catFacts.CatApiService
import com.example.practicaapis.data.remote.catFacts.Data
import com.example.practicaapis.data.remote.catFacts.catFacts
import com.example.practicaapis.model.CatBreed
import com.example.practicaapis.util.Resultado
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CatCatalogTest {
    @Test
    fun completePaginationIsCachedInOrderAndDeduplicated() = runBlocking {
        val cache = FakeCatCacheDao()
        val service = BreedService { page ->
            if (page == 1) catFacts(1, listOf(row(" Abyssinian "), row("LaPerm", pattern = " ")), last_page = 2)
            else catFacts(2, listOf(row("abyssinian"), row("Aegean")), last_page = 2)
        }
        val repository = CatRepository(cache, service) { 42L }

        val result = repository.getCatalog()

        assertEquals(Resultado.Exito(com.example.practicaapis.data.CatSyncResult(3, 42L)), result)
        assertEquals(listOf("Abyssinian", "LaPerm", "Aegean"), repository.observeCatalog().first().map { it.name })
        assertEquals(listOf(0, 1, 2), cache.rows.value.map { it.position })
        assertNull(repository.getCachedBreed("laperm")?.pattern)
        assertTrue(repository.isCatalogSynced())
    }

    @Test
    fun validEmptyCatalogIsMarkedAsSynchronized() = runBlocking {
        val cache = FakeCatCacheDao()
        val repository = CatRepository(cache, BreedService { catFacts(1, emptyList(), last_page = 1) })
        assertTrue(repository.getCatalog() is Resultado.Exito)
        assertTrue(repository.getCachedCatalog().isEmpty())
        assertTrue(repository.isCatalogSynced())
    }

    @Test
    fun failedIntermediatePageKeepsOldCatalogAndRetryReplacesIt() = runBlocking {
        val cache = FakeCatCacheDao()
        var fail = false
        val service = BreedService { page ->
            if (fail && page == 2) throw IOException("offline")
            catFacts(page, listOf(row(if (page == 1) "Old" else "New")), last_page = 2)
        }
        val repository = CatRepository(cache, service)
        assertTrue(repository.getCatalog() is Resultado.Exito)
        val old = repository.getCachedCatalog()
        fail = true
        assertTrue(repository.getCatalog() is Resultado.Error)
        assertEquals(old, repository.getCachedCatalog())
        fail = false
        assertTrue(repository.getCatalog() is Resultado.Exito)
        assertEquals(listOf("Old", "New"), repository.getCachedCatalog().map { it.name })
    }

    @Test
    fun offlineStateStillSearchesAndFindsDetails() {
        val breeds = listOf(CatBreed("LaPerm", null, "Mutation", "Rex", null))
        val state = CatUiState(catalog = breeds, query = "lap", filter = CoatFilter.Curly, loading = false)
        assertEquals(breeds, state.breeds)
        assertEquals("LaPerm", state.catalog.first().name)
        assertFalse(state.error)
    }

    @Test
    fun cancellationPropagatesOutOfRepository() {
        assertThrows(CancellationException::class.java) {
            runBlocking {
                CatRepository(FakeCatCacheDao(), BreedService { throw CancellationException() }).getCatalog()
            }
        }
    }

    private fun row(name: String, pattern: String = "Ticked") =
        Data(name, "Short", "Country", "Natural", pattern)

    private class BreedService(private val response: (Int) -> catFacts) : CatApiService {
        override suspend fun getCatBreeds(limit: Int?, page: Int?) = response(checkNotNull(page))
        override suspend fun getRandomCatFact(maxLength: Int?) = error("Unexpected random fact request")
        override suspend fun getCatFacts(limit: Int?, maxLength: Int?) = error("Unexpected facts request")
    }
}
