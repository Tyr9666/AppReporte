package com.example.appreporte.data.repository

/**
 * Detecta incidencias que pertenecen a JUMAPA (agua potable, drenaje y
 * alcantarillado). Esas incidencias no se registran en SIAC: se redirigen al
 * portal de la ventanilla virtual de JUMAPA.
 */
object JumapaDetector {

    private val palabrasClave = listOf(
        "jumapa",
        "fuga de agua",
        "sin agua",
        "falta de agua",
        "agua potable",
        "toma de agua",
        "medidor de agua",
        "drenaje",
        "alcantarilla",
        "alcantarillado",
        "aguas negras",
        "tubo roto",
        "tuberia rota"
    )

    fun esIncidencia(descripcion: String): Boolean {
        val normalizado = ColoniaMatcher.normalize(descripcion)
        if (normalizado.isEmpty()) return false
        return palabrasClave.any { normalizado.contains(it) }
    }

    fun esAreaJumapa(nombreArea: String): Boolean {
        val normalizado = ColoniaMatcher.normalize(nombreArea)
        if (normalizado.isEmpty()) return false
        return normalizado.contains("jumapa") ||
            normalizado.contains("agua potable") ||
            normalizado.contains("drenaje") ||
            normalizado.contains("alcantarillado") ||
            normalizado.contains("sistema de agua")
    }
}
