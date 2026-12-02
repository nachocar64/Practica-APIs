package com.example.practicaapis.data

import com.example.practicaapis.data.remote.extinctAnimals.AnimalResponse
import com.example.practicaapis.data.remote.extinctAnimals.Data
import com.example.practicaapis.data.remote.extinctAnimals.ExtinctAnimalsApiService
import com.example.practicaapis.model.ExtinctAnimal
import com.example.practicaapis.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ExtinctAnimalsRepositoryTest {

    private val cache = FakeExtinctAnimalsCacheDao()

    // --- Mapeo de la respuesta remota (pruebas originales, adaptadas a la inyección del DAO) ---

    @Test
    fun discoveryIncludesAnimalsWithoutImages() = runBlocking {
        val repository = repository { requiresImage ->
            assertEquals(false, requiresImage)
            AnimalResponse(listOf(record), "success")
        }

        val animal = (repository.discover() as Resultado.Exito<ExtinctAnimal?>).datos!!
        assertEquals("Raphus cucullatus", animal.displayName)
        assertEquals("raphus cucullatus", animal.id)
        assertNull(animal.imageUrl)
        assertNull(animal.description)
        assertEquals("https://en.wikipedia.org/wiki/Dodo", animal.wikipediaUrl)
    }

    @Test
    fun wikimediaThumbnailUsesASupportedWidthWithoutChangingTheFile() = runBlocking {
        val file = "Example%20animal.svg"
        val directory = "https://upload.wikimedia.org/wikipedia/commons/thumb/0/01/$file"
        val sample = record.copy(imageSrc = "$directory/220px-$file.png")
        val repository = repository { AnimalResponse(listOf(sample), "success") }

        val animal = (repository.discover() as Resultado.Exito<ExtinctAnimal?>).datos!!
        assertEquals("$directory/250px-$file.png", animal.imageUrl)
    }

    @Test
    fun missingScientificNameIsAnError() = runBlocking {
        val repository = repository { AnimalResponse(listOf(record.copy(binomialName = "")), "success") }
        assertTrue(repository.discover() is Resultado.Error)
    }

    @Test
    fun emptySuccessIsAnEmptyDiscovery() = runBlocking {
        val repository = repository { AnimalResponse(emptyList(), "success") }
        assertEquals(Resultado.Exito(null), repository.discover())
    }

    @Test
    fun networkFailureIsAnError() = runBlocking {
        val repository = repository { throw IOException("offline") }
        assertTrue(repository.discover() is Resultado.Error)
    }

    @Test
    fun cancellationPropagates() = runBlocking {
        val cancellation = CancellationException("cancelled")
        val repository = repository { throw cancellation }
        val result = runCatching { repository.discover() }
        assertSame(cancellation, result.exceptionOrNull())
    }

    // --- Caché offline-first ---

    @Test
    fun successfulDiscoveryIsWrittenToRoomBeforeReturning() = runBlocking {
        val repository = repository(now = 500L) { AnimalResponse(listOf(record), "success") }

        val result = repository.discover()

        assertTrue(result is Resultado.Exito)
        val stored = cache.animals.value.getValue("raphus cucullatus")
        assertEquals("Raphus cucullatus", stored.binomialName)
        assertNull(stored.commonName)
        assertEquals(500L, stored.lastDiscoveredAt)
        assertEquals("raphus cucullatus", cache.discoveryState.value?.featuredAnimalId)
        assertEquals("Raphus cucullatus", repository.observeFeatured().first()?.binomialName)
        assertTrue(repository.hasCachedDiscovery())
    }

    @Test
    fun noCacheMeansNoFeaturedAnimal() = runBlocking {
        val repository = repository { error("Should not be called") }
        assertFalse(repository.hasCachedDiscovery())
        assertNull(repository.observeFeatured().first())
        assertTrue(repository.observeCollection().first().isEmpty())
    }

    @Test
    fun repeatedDiscoveryDoesNotDuplicateByScientificNameAndKeepsCollectionOrder() = runBlocking {
        val responses = ArrayDeque(
            listOf(
                record,
                record.copy(binomialName = "Pinguinus impennis", commonName = "Great auk"),
                // Mismo animal con otra capitalización y datos actualizados.
                record.copy(binomialName = "RAPHUS CUCULLATUS", location = "Mauritius island")
            )
        )
        val repository = repository { AnimalResponse(listOf(responses.removeFirst()), "success") }

        repeat(3) { repository.discover() }

        val collection = repository.observeCollection().first()
        assertEquals(listOf("pinguinus impennis", "raphus cucullatus"), collection.map { it.id })
        val featured = repository.observeFeatured().first()!!
        assertEquals("raphus cucullatus", featured.id)
        assertEquals("Mauritius island", featured.location)
        // La posición en la colección es la del primer descubrimiento.
        assertEquals(1L, cache.animals.value.getValue("raphus cucullatus").discoveryOrder)
    }

    @Test
    fun emptyResponseKeepsTheCurrentAnimal() = runBlocking {
        var empty = false
        val repository = repository {
            AnimalResponse(if (empty) emptyList() else listOf(record), "success")
        }
        repository.discover()
        empty = true

        assertEquals(Resultado.Exito(null), repository.discover())
        assertEquals("raphus cucullatus", repository.observeFeatured().first()?.id)
        assertEquals(1, repository.observeCollection().first().size)
    }

    @Test
    fun offlineErrorKeepsTheCachedData() = runBlocking {
        var offline = false
        val repository = repository {
            if (offline) throw IOException("airplane mode")
            AnimalResponse(listOf(record), "success")
        }
        repository.discover()
        offline = true

        assertTrue(repository.discover() is Resultado.Error)
        assertEquals("raphus cucullatus", repository.observeFeatured().first()?.id)
        assertEquals(1, repository.observeCollection().first().size)
    }

    @Test
    fun localWriteFailureIsReportedAsAnError() = runBlocking {
        cache.failWrites = true
        val repository = repository { AnimalResponse(listOf(record), "success") }

        assertTrue(repository.discover() is Resultado.Error)
        assertNull(repository.observeFeatured().first())
    }

    private fun repository(now: Long = 1L, response: suspend (Boolean?) -> AnimalResponse) =
        ExtinctAnimalsRepository(
            cacheDao = cache,
            apiService = object : ExtinctAnimalsApiService {
                override suspend fun obtenerAnimalAleatorio(requiereImagen: Boolean?) = response(requiereImagen)
                override suspend fun obtenerAnimales(cantidad: Int): AnimalResponse =
                    error("Discovery should call the random endpoint")
            },
            clock = { now }
        )

    private val record = Data(
        binomialName = "Raphus cucullatus",
        commonName = "false",
        imageSrc = "false",
        lastRecord = "1662",
        location = "Mauritius",
        shortDesc = "false",
        wikiLink = "https://en.wikipedia.org/wiki/Dodo"
    )
}
