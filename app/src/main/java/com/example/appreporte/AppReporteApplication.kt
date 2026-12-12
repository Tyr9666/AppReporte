package com.example.appreporte

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.remote.ClasificadorApi
import com.example.appreporte.data.repository.SiacRepositoryProvider
import com.example.appreporte.util.NotificacionesReporte
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Registra el canal de notificaciones y sincroniza automáticamente los
 * reportes pendientes cuando el dispositivo recupera internet.
 */
class AppReporteApplication : Application() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NotificacionesReporte.crearCanal(this)
        scope.launch { ClasificadorApi.despertar() }
        registrarMonitorRed()
    }

    private fun registrarMonitorRed() {
        try {
            val manager = getSystemService(ConnectivityManager::class.java) ?: return
            manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    scope.launch {
                        val repositorio = SiacRepositoryProvider.obtener(this@AppReporteApplication)
                        when (val resultado = repositorio.sincronizarPendientes()) {
                            is ResultadoSiac.Exito -> {
                                if (resultado.datos > 0) {
                                    NotificacionesReporte.notificar(
                                        this@AppReporteApplication,
                                        1001,
                                        "Reportes enviados",
                                        "${resultado.datos} reporte(s) pendiente(s) se enviaron a SIAC."
                                    )
                                }
                            }
                            is ResultadoSiac.Error -> Unit
                        }
                    }
                }
            })
        } catch (_: Exception) {
            // Si el dispositivo no expone el servicio, se ignora el monitor.
        }
    }
}
