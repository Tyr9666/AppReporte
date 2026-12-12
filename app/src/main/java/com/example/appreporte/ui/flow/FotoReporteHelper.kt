package com.example.appreporte.ui.flow

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Guarda las fotos de evidencia dentro del almacenamiento privado de la app
 * para que sigan disponibles sin conexión. En el modelo se serializan como una
 * lista separada por "|" dentro de `fotoUriLocal`.
 */
object FotoReporteHelper {

    private const val CARPETA = "fotos_reportes"
    private const val SEPARADOR = "|"

    fun crearArchivoTemporal(context: Context): Pair<File, Uri> {
        val carpeta = File(context.filesDir, CARPETA).apply { mkdirs() }
        val archivo = File(carpeta, "foto_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            archivo
        )
        return archivo to uri
    }

    fun copiarDesdeUri(context: Context, uri: Uri): String? {
        return try {
            val carpeta = File(context.filesDir, CARPETA).apply { mkdirs() }
            val archivo = File(carpeta, "foto_${System.currentTimeMillis()}.jpg")
            val entrada = context.contentResolver.openInputStream(uri) ?: return null
            entrada.use { input ->
                archivo.outputStream().use { output -> input.copyTo(output) }
            }
            archivo.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun uriDe(ruta: String): Uri = Uri.fromFile(File(ruta))

    fun existe(ruta: String): Boolean = File(ruta).exists()

    fun serializar(fotos: List<String>): String? {
        return fotos
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(SEPARADOR)
            .ifBlank { null }
    }

    fun deserializar(texto: String?): List<String> {
        if (texto.isNullOrBlank()) return emptyList()
        return texto.split(SEPARADOR)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
}
