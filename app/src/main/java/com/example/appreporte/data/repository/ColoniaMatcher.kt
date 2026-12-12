package com.example.appreporte.data.repository

import com.example.appreporte.data.model.ColoniaSiac
import java.text.Normalizer

/**
 * Emparejamiento tolerante del nombre de colonia que entrega el Geocoder contra
 * el catálogo oficial de colonias de SIAC. Ignora acentos, prefijos comunes
 * ("Colonia", "Col.", "Fraccionamiento", "Fracc.") y mayúsculas.
 */
object ColoniaMatcher {

    fun buscar(colonias: List<ColoniaSiac>, nombreAproximado: String): ColoniaSiac? {
        val consulta = normalize(nombreAproximado)
            .removePrefix("colonia ")
            .removePrefix("col ")
            .removePrefix("fraccionamiento ")
            .removePrefix("fracc ")
            .trim()
        if (consulta.isEmpty()) return null

        // 1. Coincidencia exacta normalizada.
        colonias.firstOrNull { normalize(it.nombre) == consulta }?.let { return it }

        // 2. Coincidencia por contención.
        colonias.firstOrNull {
            val nombre = normalize(it.nombre)
            nombre.contains(consulta) || consulta.contains(nombre)
        }?.let { return it }

        // 3. Mayor cantidad de tokens significativos en común.
        val tokensConsulta = consulta.split(" ").filter { it.length >= 3 }.toSet()
        if (tokensConsulta.isEmpty()) return null
        return colonias
            .map { colonia ->
                val tokensColonia = normalize(colonia.nombre)
                    .split(" ")
                    .filter { it.length >= 3 }
                    .toSet()
                colonia to tokensConsulta.intersect(tokensColonia).size
            }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
    }

    fun normalize(input: String): String {
        val descompuesto = Normalizer.normalize(
            input.lowercase().trim(),
            Normalizer.Form.NFD
        )
        return descompuesto
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
