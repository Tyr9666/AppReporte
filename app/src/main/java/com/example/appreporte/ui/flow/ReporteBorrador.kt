package com.example.appreporte.ui.flow

import com.example.appreporte.data.model.AreaSiac
import com.example.appreporte.data.model.Clasificacion
import com.example.appreporte.data.model.ColoniaSiac
import com.example.appreporte.data.model.ServicioSiac

/**
 * Borrador del reporte que se comparte entre las pantallas del flujo:
 * Inicio -> Ubicación -> Captura -> Confirmar clasificación -> Folio.
 */
data class ReporteBorrador(
    var area: AreaSiac? = null,
    var servicio: ServicioSiac? = null,
    var colonia: ColoniaSiac? = null,
    var calle: String = "",
    var numero: String = "",
    var entrecalle1: String = "",
    var entrecalle2: String = "",
    var latitud: Double? = null,
    var longitud: Double? = null,
    var peticion: String = "",
    var fotos: MutableList<String> = mutableListOf(),
    var nombreSolicitante: String = "",
    var domicilioSolicitante: String = "",
    var telefono: String = "",
    var mail: String = "",
    var clasificacion: Clasificacion? = null,
    var huella: String? = null
) {

    fun direccionCorta(): String {
        val partes = mutableListOf<String>()
        val via = listOf(calle.trim(), numero.trim()).filter { it.isNotEmpty() }.joinToString(" ")
        if (via.isNotEmpty()) partes.add(via)
        colonia?.nombre?.takeIf { it.isNotBlank() }?.let { partes.add(it) }
        return partes.joinToString(", ")
    }

    fun direccionCompleta(): String {
        val base = direccionCorta()
        val entreCalles = listOf(entrecalle1.trim(), entrecalle2.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" y ")
        return if (entreCalles.isNotEmpty()) {
            "$base (entre $entreCalles)"
        } else {
            base
        }
    }
}
