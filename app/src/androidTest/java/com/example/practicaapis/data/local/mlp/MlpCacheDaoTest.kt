package com.example.practicaapis.data.local.mlp

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.practicaapis.data.MlpFavoritesRepository
import com.example.practicaapis.data.MlpRepository
import com.example.practicaapis.model.Pony
import com.example.practicaapis.data.remote.mlp.Data
import com.example.practicaapis.data.remote.mlp.MlpApiService
import com.example.practicaapis.data.remote.mlp.PonyResponse
import com.example.practicaapis.ui.mlp.MlpViewModel
import com.example.practicaapis.util.Resultado
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MlpCacheDaoTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val testDbName = "mlp-test-${UUID.randomUUID()}.db"

    @After
    fun deleteTestDatabase() {
        context.deleteDatabase(testDbName)
    }

    @Test
    fun pagingResumesAfterReopenAndCountsInvalidAndDuplicateRows() = runBlocking {
        val api = TestPonyApi().apply {
            pages[0] = listOf(pony(9, "Rarity"), pony(9, "Duplicate"), pony(2, "Applejack"), pony(0, ""))
            pages[4] = listOf(pony(2, "Applejack"), pony(1, "Twilight"))
            characters["rarity"] = listOf(pony(9, "Rarity"), pony(7, "Rarity from search"))
        }
        withDatabase { db ->
            val repository = MlpRepository(db.mlpCacheDao(), api)
            assertTrue(repository.loadCatalogPage(4) is Resultado.Exito)
            val (catalog, cursor) = repository.observeCatalog().first()
            assertEquals(listOf(9, 2), catalog.map { it.id })
            assertEquals("Rarity", catalog.first().name)
            assertEquals(listOf("https://example.test/image.png"), catalog.first().images)
            assertEquals(listOf("Unicorn"), catalog.first().species)
            assertEquals(4, cursor?.nextOffset)
            assertEquals(true, cursor?.hasMore)
            assertTrue(repository.search("rarity") is Resultado.Exito)
            assertEquals(cursor, db.mlpCacheDao().getCatalogState())
        }

        withDatabase { db ->
            val repository = MlpRepository(db.mlpCacheDao(), api)
            assertTrue(repository.loadCatalogPage(4, onlyIfMissing = true) is Resultado.Exito)
            assertEquals(listOf(0), api.offsets)
            assertEquals("Rarity", repository.observeDetail(9).first()?.name)
            api.failure = IOException("Offline after reopen")
            assertTrue(repository.search("rarity") is Resultado.Error)
            assertEquals(listOf(9, 7), repository.observeSearch("rarity").first().ponies.map { it.id })
            assertTrue(repository.search("7") is Resultado.Error)
            val local = repository.observeSearch("7").first()
            assertTrue(local.isPartial)
            assertEquals(listOf(7), local.ponies.map { it.id })
            assertEquals(4, db.mlpCacheDao().getCatalogState()?.nextOffset)
            api.failure = null

            assertTrue(repository.loadCatalogPage(4) is Resultado.Exito)
            val (catalog, cursor) = repository.observeCatalog().first()
            assertEquals(listOf(0, 4), api.offsets)
            assertEquals(listOf(9, 2, 1), catalog.map { it.id })
            assertEquals(6, cursor?.nextOffset)
            assertEquals(false, cursor?.hasMore)
        }
    }

    @Test
    fun searchesAndDetailsPreserveCatalogAndOfflineData() = runBlocking {
        val api = TestPonyApi().apply {
            pages[0] = listOf(pony(9, "Rarity"), pony(2, "Applejack"))
            characters["rainbow+dash"] = listOf(pony(5, "Rainbow Dash"), pony(3, "Rainbow Dash (human)"))
            characters["6"] = listOf(pony(6, "Spike"))
        }
        withDatabase { db ->
            val repository = MlpRepository(db.mlpCacheDao(), api)
            assertTrue(repository.loadCatalogPage(2) is Resultado.Exito)
            val originalCatalog = repository.observeCatalog().first()

            val local = repository.observeSearch("rar").first()
            assertTrue(local.isPartial)
            assertEquals(listOf(9), local.ponies.map { it.id })

            assertTrue(repository.search("rainbow  dash") is Resultado.Exito)
            val saved = repository.observeSearch("rainbow dash").first()
            assertFalse(saved.isPartial)
            assertEquals(listOf(5, 3), saved.ponies.map { it.id })

            assertTrue(repository.search("no match") is Resultado.Exito)
            assertFalse(repository.observeSearch("no match").first().isPartial)
            assertTrue(repository.observeSearch("no match").first().ponies.isEmpty())

            assertTrue(repository.loadDetail(6, favorite = null, refresh = false) is Resultado.Exito)
            val detail = repository.observeDetail(6).first()
            assertEquals("Spike", detail?.name)

            api.failure = IOException("Offline")
            assertTrue(repository.loadCatalogPage(2) is Resultado.Error)
            assertTrue(repository.search("rainbow dash") is Resultado.Error)
            assertTrue(repository.loadDetail(6, favorite = null, refresh = true) is Resultado.Error)
            assertEquals(originalCatalog, repository.observeCatalog().first())
            assertEquals(saved, repository.observeSearch("rainbow dash").first())
            assertEquals(detail, repository.observeDetail(6).first())
        }
        withDatabase { db ->
            val repository = MlpRepository(db.mlpCacheDao(), api)
            assertEquals(listOf(5, 3), repository.observeSearch("rainbow dash").first().ponies.map { it.id })
            assertTrue(repository.loadDetail(6, favorite = null, refresh = false) is Resultado.Exito)
            assertEquals("Spike", repository.observeDetail(6).first()?.name)
        }
    }

    @Test
    fun favoriteSnapshotSeedsOfflineGalleryAndRemainsIndependent() = runBlocking {
        withDatabase(inMemory = true) { db ->
            val favorites = MlpFavoritesRepository(db.mlpFavoriteDao())
            val api = TestPonyApi().apply { failure = IOException("Offline") }
            val repository = MlpRepository(db.mlpCacheDao(), api)
            val saved = Pony(
                id = 12,
                name = "Rarity",
                alias = null,
                images = listOf("https://example.test/a,b.png", "https://example.test/second.png"),
                species = listOf("Unicorn", "Human, alternate"),
                occupation = null,
                residence = "Ponyville",
                sex = null,
                url = null
            )
            favorites.addFavorite(saved)
            assertEquals(listOf(saved), favorites.getFavorites().first())
            assertEquals(
                Resultado.Exito(true),
                repository.loadDetail(saved.id, favorites.getFavoriteById(saved.id), refresh = false)
            )
            assertEquals(saved, repository.observeDetail(saved.id).first())
            assertTrue(repository.observeCatalog().first().first.isEmpty())
            assertEquals(null, db.mlpCacheDao().getCatalogState())
            assertTrue(repository.loadDetail(saved.id, favorite = null, refresh = true) is Resultado.Error)
            assertEquals(listOf(saved), favorites.getFavorites().first())
            favorites.removeFavorite(saved.id)
            assertTrue(favorites.getFavorites().first().isEmpty())
            assertEquals(saved, repository.observeDetail(saved.id).first())
        }
    }

    @Test
    fun recreatedViewModelRestoresQueryAndFavoritesAndRetriesOfflineSearch() = runBlocking {
        withDatabase(inMemory = true) { db ->
            val api = TestPonyApi().apply {
                pages[0] = listOf(pony(9, "Rarity"))
                characters["rar"] = listOf(pony(9, "Rarity"))
            }
            val repository = MlpRepository(db.mlpCacheDao(), api)
            assertTrue(repository.loadCatalogPage(20) is Resultado.Exito)
            api.failure = IOException("Offline")
            val savedState = SavedStateHandle()
            val originalScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val restoredScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val original = MlpViewModel(repository, null, originalScope, savedState)
                original.changeQuery("rar")
                original.showFavorites(true)
                originalScope.cancel()

                val restoredHandle = SavedStateHandle(
                    savedState.keys().associateWith { savedState.get<Any>(it) }
                )
                val restored = MlpViewModel(repository, null, restoredScope, restoredHandle)
                val offline = withTimeout(5_000) {
                    restored.state.first { it.searchError && it.searchResults.isNotEmpty() }
                }
                assertTrue(offline.showingFavorites)
                assertEquals("rar", offline.query)
                assertTrue(offline.searchIsPartial)
                assertEquals(listOf(9), offline.searchResults.map { it.id })

                api.failure = null
                restored.showFavorites(false)
                restored.retry()
                val retried = withTimeout(5_000) {
                    restored.state.first {
                        !it.showingFavorites && !it.loadingSearch && !it.searchError &&
                            !it.searchIsPartial && it.searchResults.isNotEmpty()
                    }
                }
                assertEquals(listOf(9), retried.searchResults.map { it.id })
                assertEquals(1, db.mlpCacheDao().getCatalogState()?.nextOffset)
            } finally {
                originalScope.cancel()
                restoredScope.cancel()
            }
        }
    }

    @Test
    fun cancellationPropagatesWithoutWritingCursor() = runBlocking {
        withDatabase(inMemory = true) { db ->
            val api = TestPonyApi().apply { failure = CancellationException("Cancelled") }
            val repository = MlpRepository(db.mlpCacheDao(), api)
            try {
                repository.loadCatalogPage(2)
                fail("Expected cancellation")
            } catch (expected: CancellationException) {
                assertEquals("Cancelled", expected.message)
            }
            assertEquals(null, db.mlpCacheDao().getCatalogState())
        }
    }

    @Test
    fun migrationValidatesSchemaAndPreservesFavorites() = runBlocking {
        val assetPath = "${MlpDatabase::class.java.canonicalName}/1.json"
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val schema = assets.open(assetPath).bufferedReader().use { reader ->
            JSONObject(reader.readText()).getJSONObject("database")
        }
        context.openOrCreateDatabase(testDbName, Context.MODE_PRIVATE, null).use { db ->
            val favorites = schema.getJSONArray("entities").getJSONObject(0)
            val createFavorites = favorites.getString("createSql")
                .replace("\${TABLE_NAME}", favorites.getString("tableName"))
            db.execSQL(createFavorites)
            val setup = schema.getJSONArray("setupQueries")
            for (index in 0 until setup.length()) {
                db.execSQL(setup.getString(index))
            }
            db.version = schema.getInt("version")
            db.execSQL(
                "INSERT INTO mlp_favorites (id, name, images, species, savedAt) VALUES (?, ?, ?, ?, ?)",
                arrayOf<Any>(9, "Rarity", "[\"image.png\"]", "[\"Unicorn\"]", 123L)
            )
        }

        withDatabase { db ->
            assertEquals(
                MlpFavoriteEntity(
                    id = 9,
                    name = "Rarity",
                    images = listOf("image.png"),
                    species = listOf("Unicorn"),
                    savedAt = 123L
                ),
                db.mlpFavoriteDao().getFavoriteById(9)
            )
            assertTrue(db.mlpCacheDao().observeCatalog().first().isEmpty())
        }
    }

    private suspend fun withDatabase(
        inMemory: Boolean = false,
        block: suspend (MlpDatabase) -> Unit
    ) {
        val database = if (inMemory) {
            Room.inMemoryDatabaseBuilder(context, MlpDatabase::class.java).build()
        } else {
            Room.databaseBuilder(context, MlpDatabase::class.java, testDbName)
                .addMigrations(MlpDatabase.MIGRATION_1_2)
                .build()
        }
        try {
            block(database)
        } finally {
            database.close()
        }
    }

    private fun pony(id: Int, name: String) =
        Data("", id, listOf("https://example.test/image.png"), listOf("Unicorn"), name, "", "", "", "")

    private class TestPonyApi : MlpApiService {
        val pages = mutableMapOf<Int, List<Data>>()
        val characters = mutableMapOf<String, List<Data>>()
        val offsets = mutableListOf<Int>()
        var failure: Exception? = null

        override suspend fun obtenerPersonajes(limite: Int, desplazamiento: Int): PonyResponse {
            offsets += desplazamiento
            failure?.let { throw it }
            return PonyResponse(pages[desplazamiento].orEmpty(), 200)
        }

        override suspend fun obtenerPersonaje(personaje: String): PonyResponse {
            failure?.let { throw it }
            return PonyResponse(characters[personaje].orEmpty(), 200)
        }
    }
}
