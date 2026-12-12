package com.example.appreporte.data.repository

import android.content.Context
import com.example.appreporte.util.NetworkUtils

/**
 * Punto único para obtener la implementación de SIAC que consume la UI.
 *
 * Para alternar entre datos falsos y el servicio real:
 *  - Cambia [usarMock] a `true` para probar sin servidor.
 *  - Deja [usarMock] en `false` (modo por defecto) para consumir
 *    `https://hackaton2026.celaya.gob.mx/WebService.asmx`.
 */
object SiacRepositoryProvider {

    const val MOCK_POR_DEFECTO = false

    @Volatile
    var usarMock: Boolean = MOCK_POR_DEFECTO

    @Volatile
    private var instancia: SiacRepository? = null

    fun obtener(context: Context): SiacRepository {
        val actual = instancia
        if (actual != null) return actual
        return synchronized(this) {
            instancia ?: crear(context.applicationContext).also { instancia = it }
        }
    }

    fun reiniciar() {
        synchronized(this) {
            instancia = null
        }
    }

    private fun crear(context: Context): SiacRepository {
        return if (usarMock) {
            MockSiacRepository(
                isOnline = { NetworkUtils.hayConexion(context) }
            )
        } else {
            SoapSiacRepository.crear(context)
        }
    }
}
