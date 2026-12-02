package com.example.practicaapis.data

import com.example.practicaapis.data.local.extinctAnimals.ExtinctAnimalsCacheDao
import com.example.practicaapis.data.mappers.toCacheEntity
import com.example.practicaapis.data.mappers.toExtinctAnimal
import com.example.practicaapis.data.remote.RetrofitClient
import com.example.practicaapis.data.remote.extinctAnimals.ExtinctAnimalsApiService
import com.example.practicaapis.model.ExtinctAnimal
import com.example.practicaapis.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.io.IOException

/**
 * Coordina la API y Room. Room es la fuente única de verdad: la UI observa [observeFeatured] y
 * [observeCollection], y [discover] solo escribe en la caché e informa del resultado.
 */
class ExtinctAnimalsRepository(
    private val cacheDao: ExtinctAnimalsCacheDao,
    private val apiService: ExtinctAnimalsApiService = RetrofitClient.extinctAnimalsApiService,
    private val clock: () -> Long = System::currentTimeMillis
) {
    fun observeFeatured(): Flow<ExtinctAnimal?> =
        cacheDao.observeFeatured().map { it?.toExtinctAnimal() }

    fun observeCollection(): Flow<List<ExtinctAnimal>> =
        cacheDao.observeCollection().map { entities -> entities.map { it.toExtinctAnimal() } }

    suspend fun hasCachedDiscovery(): Boolean = cacheDao.hasFeatured()

    /**
     * Pide un animal aleatorio y, si llega uno válido, lo guarda en Room antes de devolver éxito.
     * `Exito(null)` significa que la API respondió bien pero sin animales; en ese caso, igual que
     * ante un error, la caché existente no se modifica.
     */
    suspend fun discover(): Resultado<ExtinctAnimal?> {
        val fetched = fetchRandomAnimal()
        val animal = (fetched as? Resultado.Exito)?.datos ?: return fetched
        return try {
            // La red ya terminó: la transacción solo contiene escrituras locales.
            cacheDao.saveDiscovery(animal.toCacheEntity(discoveredAt = clock()))
            fetched
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Resultado.Error("Could not save the discovered animal on this device.")
        }
    }

    private suspend fun fetchRandomAnimal(): Resultado<ExtinctAnimal?> = try {
        val response = apiService.obtenerAnimalAleatorio(requiereImagen = false)
        val records = requireNotNull(response.data)

        when {
            response.status != "success" ->
                Resultado.Error("The Extinct Animals API returned an unsuccessful response.")
            records.isEmpty() -> Resultado.Exito(null)
            else -> records.firstOrNull()?.toExtinctAnimal()?.let { Resultado.Exito(it) }
                ?: Resultado.Error("The response is missing the animal's scientific name.")
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: HttpException) {
        Resultado.Error("The Extinct Animals API returned HTTP ${error.code()}.")
    } catch (_: IOException) {
        Resultado.Error("Could not reach the Extinct Animals API or read its response.")
    } catch (_: Exception) {
        Resultado.Error("The Extinct Animals API returned an invalid response.")
    }
}
