package com.example.appreporte.data.remote

import com.example.appreporte.data.model.AreaSiac
import com.example.appreporte.data.model.ColoniaSiac
import com.example.appreporte.data.model.EstadoReporteSiac
import com.example.appreporte.data.model.EstatusReporteSiac
import com.example.appreporte.data.model.ServicioSiac
import org.json.JSONArray
import org.json.JSONObject

/**
 * Parsea las cadenas JSON (`{"Table": [...]}`) extraídas de las respuestas SOAP de SIAC.
 */
object SiacJsonParser {

    fun parseAreas(jsonText: String): List<AreaSiac> {
        val table = extractTableArray(jsonText)
        val result = ArrayList<AreaSiac>(table.length())
        for (i in 0 until table.length()) {
            val obj = table.optJSONObject(i) ?: continue
            val clave = obj.optStringClean("claveArea")
            val nombreRaw = obj.optStringClean("nombre")
            if (clave.isNotEmpty()) {
                result.add(
                    AreaSiac(
                        claveArea = clave,
                        nombreRaw = nombreRaw,
                        nombreLegible = formatAreaName(nombreRaw)
                    )
                )
            }
        }
        return result
    }

    fun parseServicios(jsonText: String, claveArea: String): List<ServicioSiac> {
        val table = extractTableArray(jsonText)
        val result = ArrayList<ServicioSiac>(table.length())
        for (i in 0 until table.length()) {
            val obj = table.optJSONObject(i) ?: continue
            val clave = obj.optStringClean("claveServicio")
            val servicio = obj.optStringClean("servicio")
            if (clave.isNotEmpty() && servicio.isNotEmpty()) {
                val tiempoRaw = obj.optNullableStringClean("tiempoRespuesta")
                    ?: obj.optNullableStringClean("tiempo")
                result.add(
                    ServicioSiac(
                        claveServicio = clave,
                        claveArea = claveArea,
                        servicio = servicio,
                        descripcion = obj.optStringClean("descripcion"),
                        tiempoRespuesta = tiempoRaw,
                        direccion = obj.optStringClean("Direccion"),
                        departamento = obj.optStringClean("Departamento")
                    )
                )
            }
        }
        return result
    }

    fun parseColonias(jsonText: String): List<ColoniaSiac> {
        val table = extractTableArray(jsonText)
        val result = ArrayList<ColoniaSiac>(table.length())
        for (i in 0 until table.length()) {
            val obj = table.optJSONObject(i) ?: continue
            val clave = obj.optStringClean("claveColonia")
            val nombre = obj.optStringClean("Colonia")
            val esPlaceholder = clave == "1" || nombre.startsWith("SELECCIONE", ignoreCase = true)
            if (clave.isNotEmpty() && nombre.isNotEmpty() && !esPlaceholder) {
                result.add(
                    ColoniaSiac(
                        claveColonia = clave,
                        nombre = nombre
                    )
                )
            }
        }
        return result
    }

    fun parseRegistroFolio(jsonText: String): String {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty()) {
            throw IllegalStateException("SIAC devolvió una respuesta vacía al registrar el reporte.")
        }

        // Algunos entornos ASMX devuelven JSON {"Table": [{"Column1": 12345}]}
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val table = extractTableArray(trimmed)
            if (table.length() == 0) {
                throw IllegalStateException("SIAC no devolvió ningún folio en Table.")
            }
            val firstRow = table.optJSONObject(0)
                ?: throw IllegalStateException("Formato inesperado en la fila de folio SIAC.")
            val folio = firstRow.optStringClean("Column1")
                .ifEmpty { firstRow.optStringClean("claveReporte") }
                .ifEmpty { firstRow.optStringClean("folio") }
            if (folio.isEmpty()) {
                throw IllegalStateException("No se encontró 'Column1' en la respuesta de registro SIAC.")
            }
            return folio
        }

        // Respaldo por si devolviera el folio en texto plano
        return trimmed
    }

    fun parseEstatus(jsonText: String, folioConsultado: String): EstatusReporteSiac? {
        val table = extractTableArray(jsonText)
        if (table.length() == 0) return null

        val candidatos = ArrayList<EstatusReporteSiac>(table.length())
        for (i in 0 until table.length()) {
            val obj = table.optJSONObject(i) ?: continue
            val claveReporte = obj.optStringClean("claveReporte").ifEmpty { folioConsultado }
            val estatusCode = if (obj.has("estatus") && !obj.isNull("estatus")) {
                obj.optInt("estatus", -1)
            } else {
                null
            }
            val estatusTexto = obj.optStringClean("estatus1")
            val estado = EstadoReporteSiac.fromCodigo(estatusCode, estatusTexto)
            val observaciones = obj.optStringClean("Observaciones")
                .ifEmpty { obj.optStringClean("observaciones") }
            // OJO: La API real devuelve la llave con un espacio: "fecha Captura"
            val fechaCaptura = obj.optStringClean("fecha Captura")
                .ifEmpty { obj.optStringClean("fechaCaptura") }
            val fechaModificacion = obj.optStringClean("fechaModificacion")

            candidatos.add(
                EstatusReporteSiac(
                    folio = claveReporte,
                    estado = estado,
                    estatusTexto = estatusTexto.ifEmpty { estado.etiqueta },
                    observaciones = observaciones,
                    fechaCaptura = fechaCaptura,
                    fechaModificacion = fechaModificacion
                )
            )
        }

        if (candidatos.isEmpty()) return null

        // Si hay múltiples filas para el mismo folio (como se observó en vivo con 49294),
        // prioriza la actualización más reciente que tenga observaciones.
        return candidatos.maxWithOrNull(
            compareBy<EstatusReporteSiac>(
                { it.fechaModificacion },
                { it.observaciones.isNotBlank() }
            )
        )
    }

    internal fun formatAreaName(raw: String): String {
        return when (raw.trim()) {
            "ReportedeAseoPublico" -> "Aseo Público"
            "ReportedeAlumbradoPublico" -> "Alumbrado Público"
            "ReportedeParquesyJardines" -> "Parques y Jardines"
            else -> raw
                .removePrefix("Reportede")
                .replace(Regex("([a-z])([A-Z])"), "$1 $2")
                .trim()
                .ifEmpty { raw.trim() }
        }
    }

    private fun extractTableArray(jsonText: String): JSONArray {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty()) return JSONArray()
        if (trimmed.startsWith("[")) return JSONArray(trimmed)
        val root = JSONObject(trimmed)
        return root.optJSONArray("Table") ?: JSONArray()
    }

    private fun JSONObject.optStringClean(key: String): String {
        if (!has(key) || isNull(key)) return ""
        val value = opt(key) ?: return ""
        return value.toString().trim()
    }

    private fun JSONObject.optNullableStringClean(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val cleaned = opt(key)?.toString()?.trim().orEmpty()
        return cleaned.ifEmpty { null }
    }
}
