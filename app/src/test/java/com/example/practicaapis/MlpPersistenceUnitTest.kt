package com.example.practicaapis

import com.example.practicaapis.data.MlpFavoritesRepository
import com.example.practicaapis.data.MlpRepository
import com.example.practicaapis.data.local.mlp.MlpCacheDao
import com.example.practicaapis.data.local.mlp.MlpCacheEntity
import com.example.practicaapis.data.local.mlp.MlpCatalogEntryEntity
import com.example.practicaapis.data.local.mlp.MlpCatalogStateEntity
import com.example.practicaapis.data.local.mlp.MlpSearchEntryEntity
import com.example.practicaapis.data.local.mlp.MlpSearchQueryEntity
import com.example.practicaapis.data.local.mlp.MlpFavoriteDao
import com.example.practicaapis.data.local.mlp.MlpFavoriteEntity
import com.example.practicaapis.data.local.mlp.MlpTypeConverters
import com.example.practicaapis.data.mappers.toFavoriteEntity
import com.example.practicaapis.data.mappers.toPony
import com.example.practicaapis.data.remote.mlp.Data
import com.example.practicaapis.data.remote.mlp.MlpApiService
import com.example.practicaapis.data.remote.mlp.PonyResponse
import com.example.practicaapis.model.Pony
import com.example.practicaapis.ui.mlp.MlpDetailUiState
import com.example.practicaapis.ui.mlp.MlpDetailViewModel
import com.example.practicaapis.ui.mlp.MlpViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeMlpFavoriteDao(
    private val artificialDelayMs: Long = 0L
) : MlpFavoriteDao {
    private val rows = MutableStateFlow<Map<Int, MlpFavoriteEntity>>(emptyMap())

    override fun getAllFavorites(): Flow<List<MlpFavoriteEntity>> =
        rows.map { map ->
            map.values.sortedWith(
                compareByDescending<MlpFavoriteEntity> { it.savedAt }.thenBy { it.id }
            )
        }

    override fun getFavoriteIds(): Flow<List<Int>> =
        rows.map { map -> map.keys.toList() }

    override suspend fun getFavoriteById(id: Int): MlpFavoriteEntity? {
        if (artificialDelayMs > 0L) delay(artificialDelayMs)
        return rows.value[id]
    }

    override suspend fun upsertFavorite(entity: MlpFavoriteEntity) {
        if (artificialDelayMs > 0L) delay(artificialDelayMs)
        rows.update { it + (entity.id to entity) }
    }

    override suspend fun deleteFavoriteById(id: Int) {
        if (artificialDelayMs > 0L) delay(artificialDelayMs)
        rows.update { it - id }
    }

    override suspend fun deleteFavorite(entity: MlpFavoriteEntity) {
        if (artificialDelayMs > 0L) delay(artificialDelayMs)
        rows.update { it - entity.id }
    }

    override suspend fun isFavorite(id: Int): Boolean {
        if (artificialDelayMs > 0L) delay(artificialDelayMs)
        return rows.value.containsKey(id)
    }
}

private class FakeMlpCacheDao : MlpCacheDao {
    private val ponies = MutableStateFlow<Map<Int, MlpCacheEntity>>(emptyMap())
    private val catalog = MutableStateFlow<List<MlpCatalogEntryEntity>>(emptyList())
    private val cursor = MutableStateFlow<MlpCatalogStateEntity?>(null)

    override fun observeCatalog() = combine(ponies, catalog) { rows, entries ->
        entries.sortedBy { it.position }.map { rows.getValue(it.ponyId) }
    }

    override fun observeCatalogState() = cursor
    override suspend fun getCatalogState() = cursor.value
    override suspend fun getMaxCatalogPosition() = catalog.value.maxOfOrNull { it.position }

    override suspend fun insertPonyIgnore(entity: MlpCacheEntity) {
        ponies.update { if (entity.id in it) it else it + (entity.id to entity) }
    }

    override suspend fun upsertPony(entity: MlpCacheEntity) {
        upsertPonies(listOf(entity))
    }

    override suspend fun upsertPonies(entities: List<MlpCacheEntity>) {
        ponies.update { it + entities.associateBy(MlpCacheEntity::id) }
    }

    override suspend fun insertCatalogEntriesIgnore(entries: List<MlpCatalogEntryEntity>) {
        catalog.update { (it + entries).distinctBy(MlpCatalogEntryEntity::ponyId) }
    }

    override suspend fun upsertCatalogState(state: MlpCatalogStateEntity) {
        cursor.value = state
    }

    override fun observePonyById(id: Int) = ponies.map { it[id] }
    override suspend fun getPonyById(id: Int) = ponies.value[id]

    override fun observeHasSearchQuery(normalizedQuery: String) = flowOf(false)
    override fun observeRemoteSearchResults(normalizedQuery: String) =
        error("Search is exercised with Room in MlpCacheDaoTest")

    override fun observeLocalSearchResults(escapedPattern: String, exactQuery: String) =
        error("Search is exercised with Room in MlpCacheDaoTest")

    override suspend fun upsertSearchQuery(entity: MlpSearchQueryEntity) =
        error("Search is exercised with Room in MlpCacheDaoTest")

    override suspend fun deleteSearchEntriesForQuery(normalizedQuery: String) =
        error("Search is exercised with Room in MlpCacheDaoTest")

    override suspend fun insertSearchEntries(entries: List<MlpSearchEntryEntity>) =
        error("Search is exercised with Room in MlpCacheDaoTest")
}

class MlpPersistenceUnitTest {

    private val twilight = Pony(
        id = 1,
        name = "Twilight Sparkle",
        alias = "Princess Twilight Sparkle",
        images = listOf(
            "https://example.test/twilight,main.png?size=large&v=1",
            "https://example.test/twilight\"alt\".png"
        ),
        species = listOf("Alicorn", "Unicorn, former", "Human"),
        occupation = "Ruler of Equestria",
        residence = "Canterlot · Castle of Friendship, Ponyville",
        sex = "Female",
        url = "https://mlp.fandom.com/wiki/Twilight_Sparkle"
    )

    private val applejack = Pony(
        id = 2,
        name = "Applejack",
        alias = null,
        images = emptyList(),
        species = listOf("Earth"),
        occupation = null,
        residence = null,
        sex = null,
        url = null
    )

    @Test
    fun typeConverters_roundTripListsLosslessly() {
        val converters = MlpTypeConverters()

        val emptyJson = converters.fromStringList(emptyList())
        assertEquals(emptyList<String>(), converters.toStringList(emptyJson))
        assertEquals(emptyList<String>(), converters.toStringList(null))
        assertEquals(emptyList<String>(), converters.toStringList("   "))

        val trickyItems = listOf(
            "https://example.test/a,b?x=1&y=2",
            "Species \"quoted\", with comma",
            "Unicode ✨"
        )
        val encoded = converters.fromStringList(trickyItems)
        val decoded = converters.toStringList(encoded)
        assertEquals(trickyItems, decoded)
    }

    @Test
    fun mappers_bidirectionalConversion_preservesAllPonyFields() {
        val entity = twilight.toFavoriteEntity(savedAt = 1_700_000_000_000L)
        assertEquals(1_700_000_000_000L, entity.savedAt)
        assertEquals(twilight.id, entity.id)
        assertEquals(twilight.name, entity.name)
        assertEquals(twilight.alias, entity.alias)
        assertEquals(twilight.images, entity.images)
        assertEquals(twilight.species, entity.species)
        assertEquals(twilight.occupation, entity.occupation)
        assertEquals(twilight.residence, entity.residence)
        assertEquals(twilight.sex, entity.sex)
        assertEquals(twilight.url, entity.url)

        val restoredTwilight = entity.toPony()
        assertEquals(twilight, restoredTwilight)

        val nullableEntity = applejack.toFavoriteEntity(savedAt = 1_700_000_000_100L)
        assertEquals(applejack, nullableEntity.toPony())
    }

    @Test
    fun favoritesRepository_crudAndOrdering() = runBlocking {
        val dao = FakeMlpFavoriteDao()
        val repo = MlpFavoritesRepository(dao)

        assertTrue(repo.getFavoriteIds().first().isEmpty())
        assertTrue(repo.getFavorites().first().isEmpty())

        dao.upsertFavorite(twilight.toFavoriteEntity(savedAt = 100L))
        dao.upsertFavorite(applejack.toFavoriteEntity(savedAt = 200L))

        assertEquals(setOf(1, 2), repo.getFavoriteIds().first())
        assertEquals(listOf(applejack, twilight), repo.getFavorites().first())
        assertEquals(twilight, repo.getFavoriteById(1))

        repo.removeFavorite(2)
        assertEquals(setOf(1), repo.getFavoriteIds().first())
        assertEquals(listOf(twilight), repo.getFavorites().first())
    }

    @Test
    fun favoritesRepository_toggleIsCoherentUnderRapidConcurrentCalls() = runBlocking {
        val dao = FakeMlpFavoriteDao(artificialDelayMs = 10L)
        val repo = MlpFavoritesRepository(dao)

        val oddResults = (1..5).map {
            async { repo.toggleFavorite(twilight) }
        }.awaitAll()
        assertEquals(listOf(true, false, true, false, true), oddResults)
        assertEquals(setOf(1), repo.getFavoriteIds().first())

        // Even number of rapid concurrent toggles starting from favorite -> stays favorite
        val evenResults = (1..4).map {
            async { repo.toggleFavorite(twilight) }
        }.awaitAll()
        assertEquals(listOf(false, true, false, true), evenResults)
        assertEquals(setOf(1), repo.getFavoriteIds().first())

        // One final toggle removes it cleanly
        assertFalse(repo.toggleFavorite(twilight))
        assertTrue(repo.getFavoriteIds().first().isEmpty())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun mlpViewModel_combinesCatalogAndFavoritesReactively() = runBlocking {
        withTimeout(5_000) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val api = object : MlpApiService {
                    override suspend fun obtenerPersonajes(limite: Int, desplazamiento: Int): PonyResponse =
                        PonyResponse(
                            status = 200,
                            data = listOf(
                                Data(
                                    alias = "Princess Twilight Sparkle",
                                    id = 1,
                                    image = listOf("https://example.test/twilight.png"),
                                    kind = listOf("Alicorn"),
                                    name = "Twilight Sparkle",
                                    occupation = "Ruler of Equestria",
                                    residence = "Canterlot",
                                    sex = "Female",
                                    url = "https://example.test/twilight"
                                )
                            )
                        )

                    override suspend fun obtenerPersonaje(personaje: String): PonyResponse =
                        PonyResponse(status = 200, data = emptyList())
                }
                val favoritesRepo = MlpFavoritesRepository(FakeMlpFavoriteDao())
                val viewModel = MlpViewModel(MlpRepository(FakeMlpCacheDao(), api), favoritesRepo, customScope = scope)

                val initial = viewModel.state.first { !it.loadingCatalog }
                assertEquals(1, initial.catalog.size)
                assertTrue(initial.favoriteIds.isEmpty())
                assertFalse(initial.showingFavorites)

                viewModel.toggleFavorite(initial.catalog.first())
                val withFav = viewModel.state.first { it.favoriteIds.contains(1) && it.favorites.size == 1 }
                assertEquals(setOf(1), withFav.favoriteIds)
                assertEquals(1, withFav.favorites.size)

                viewModel.showFavorites(true)
                assertTrue(viewModel.state.first { it.showingFavorites }.showingFavorites)

                viewModel.removeFavorite(1)
                val afterRemove = viewModel.state.first { it.favoriteIds.isEmpty() && it.favorites.isEmpty() }
                assertTrue(afterRemove.favorites.isEmpty())
            } finally {
                scope.cancel()
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun mlpDetailViewModel_supportsToggleAndOfflineSavedFavoriteFallback() = runBlocking {
        withTimeout(5_000) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val failingApi = object : MlpApiService {
                    override suspend fun obtenerPersonajes(limite: Int, desplazamiento: Int): PonyResponse {
                        throw RuntimeException("Offline")
                    }

                    override suspend fun obtenerPersonaje(personaje: String): PonyResponse {
                        throw RuntimeException("Offline")
                    }
                }
                val favoritesRepo = MlpFavoritesRepository(FakeMlpFavoriteDao())
                favoritesRepo.addFavorite(twilight)

                val detailVm = MlpDetailViewModel(MlpRepository(FakeMlpCacheDao(), failingApi), favoritesRepo, customScope = scope)
                detailVm.load(1)

                val ready = detailVm.state.first { it is MlpDetailUiState.Ready } as MlpDetailUiState.Ready
                assertEquals(twilight, ready.pony)
                assertTrue(ready.isFavorite)

                detailVm.toggleFavorite(twilight)
                val unfavorited = detailVm.state.first {
                    it is MlpDetailUiState.Ready && !it.isFavorite
                } as MlpDetailUiState.Ready
                assertFalse(unfavorited.isFavorite)

                detailVm.load(999)
                val errorState = detailVm.state.first { it is MlpDetailUiState.Error }
                assertTrue(errorState is MlpDetailUiState.Error)
            } finally {
                scope.cancel()
            }
        }
    }
}
