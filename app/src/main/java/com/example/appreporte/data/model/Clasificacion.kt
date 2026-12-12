package com.example.appreporte.data.model

/**
 * Resultado de la clasificación automática devuelto por el backend de IA (`/clasificar`).
 */
data class Clasificacion(
    val tipo: String,
    val claveArea: Int?,
    val claveServicio: Int?,
    val confianza: Double,
    val resumen: String,
    val esJumapa: Boolean,
    val requiereRevision: Boolean,
    val destino: String,
    val motivo: String
)
