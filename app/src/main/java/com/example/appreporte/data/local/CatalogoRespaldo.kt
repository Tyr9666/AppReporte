package com.example.appreporte.data.local

import android.content.Context
import android.util.Log
import com.example.appreporte.data.model.AreaSiac
import com.example.appreporte.data.model.ColoniaSiac
import com.example.appreporte.data.model.ServicioSiac
import com.example.appreporte.data.remote.SiacJsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lector de respaldo local para los catálogos SIAC empaquetados en
 * `assets/siac_respaldo/`. Se usa cuando el servidor municipal falla y no hay
 * datos en Room.
 */
class CatalogoRespaldo(context: Context) {

    private val appContext = context.applicationContext

    suspend fun areas(): List<AreaSiac> = leerAsset("areas.json") { json ->
        SiacJsonParser.parseAreas(json)
    }

    suspend fun serviciosPorArea(claveArea: String): List<ServicioSiac> {
        val claveLimpia = claveArea.trim()
        if (claveLimpia.isEmpty()) return emptyList()
        return leerAsset("servicios_$claveLimpia.json") { json ->
            SiacJsonParser.parseServicios(json, claveLimpia)
        }
    }

    suspend fun colonias(): List<ColoniaSiac> = leerAsset("colonias.json") { json ->
        SiacJsonParser.parseColonias(json)
    }

    private suspend fun <T> leerAsset(
        archivo: String,
        parser: (String) -> List<T>
    ): List<T> = withContext(Dispatchers.IO) {
        try {
            val json = appContext.assets
                .open("$CARPETA_RESPALDO/$archivo")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            parser(json)
        } catch (e: Exception) {
            logWarn("No se pudo leer respaldo '$archivo': ${e.message}")
            emptyList()
        }
    }

    private fun logWarn(mensaje: String) {
        try {
            Log.w("SIAC", mensaje)
        } catch (_: RuntimeException) {
            // Ignorado en pruebas unitarias JVM sin android.util.Log mockeado.
        }
    }

    private companion object {
        const val CARPETA_RESPALDO = "siac_respaldo"
    }
}
