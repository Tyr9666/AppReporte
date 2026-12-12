package com.example.appreporte.data.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Utilidades para preparar fotografías antes de subirlas al clasificador de IA
 * sin modificar el archivo original guardado en el dispositivo.
 */
object ImagenUtil {

    private const val MAX_BYTES_BACKEND = 5_000_000L
    private const val CALIDAD_MINIMA = 20

    fun prepararJpeg(
        origen: File,
        cacheDir: File,
        maxLado: Int = 1024,
        calidad: Int = 80
    ): File {
        require(origen.exists() && origen.length() > 0L) {
            "La imagen de origen no existe o está vacía."
        }
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(origen.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("No se pudieron leer las dimensiones de la imagen.")
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calcularInSampleSize(bounds.outWidth, bounds.outHeight, maxLado)
        }
        var bitmap = BitmapFactory.decodeFile(origen.absolutePath, decodeOptions)
            ?: throw IOException("No se pudo decodificar la imagen.")

        val rotado = aplicarOrientacionExif(bitmap, origen)
        if (rotado !== bitmap) {
            bitmap.recycle()
            bitmap = rotado
        }

        val escalado = escalarSiExcede(bitmap, maxLado)
        if (escalado !== bitmap) {
            bitmap.recycle()
            bitmap = escalado
        }

        val archivoDestino = File(cacheDir, "clasif_${origen.nameWithoutExtension}_${origen.length()}.jpg")
        try {
            comprimirConLimite(bitmap, archivoDestino, calidad.coerceIn(CALIDAD_MINIMA, 100))
        } finally {
            bitmap.recycle()
        }
        return archivoDestino
    }

    private fun calcularInSampleSize(ancho: Int, alto: Int, maxLado: Int): Int {
        var inSampleSize = 1
        val mitadAncho = ancho / 2
        val mitadAlto = alto / 2
        while (mitadAncho / inSampleSize >= maxLado || mitadAlto / inSampleSize >= maxLado) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun aplicarOrientacionExif(bitmap: Bitmap, origen: File): Bitmap {
        val orientacion = try {
            ExifInterface(origen.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientacion) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }

        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun escalarSiExcede(bitmap: Bitmap, maxLado: Int): Bitmap {
        val ladoMayor = max(bitmap.width, bitmap.height)
        if (ladoMayor <= maxLado) return bitmap

        val escala = maxLado.toFloat() / ladoMayor.toFloat()
        val nuevoAncho = (bitmap.width * escala).roundToInt().coerceAtLeast(1)
        val nuevoAlto = (bitmap.height * escala).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, nuevoAncho, nuevoAlto, true)
    }

    private fun comprimirConLimite(bitmap: Bitmap, destino: File, calidadInicial: Int) {
        var calidadActual = calidadInicial
        while (calidadActual >= CALIDAD_MINIMA) {
            FileOutputStream(destino).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, calidadActual, out)
            }
            if (destino.length() <= MAX_BYTES_BACKEND) {
                return
            }
            calidadActual -= 10
        }
    }
}
