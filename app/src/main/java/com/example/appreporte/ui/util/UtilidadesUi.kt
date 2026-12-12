package com.example.appreporte.ui.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.example.appreporte.R
import com.example.appreporte.data.model.DiagnosticoSiac
import com.example.appreporte.data.model.EstadoReporteSiac
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class EstiloEstatus(
    val etiquetaUi: String,
    @ColorRes val colorAcentoRes: Int,
    @ColorRes val colorFondoRes: Int,
    @DrawableRes val iconoRes: Int
)

// Utilidades de formato, colores de estatus, red y tarjetas de error
object UtilidadesUi {

    fun obtenerEstiloEstatus(estado: EstadoReporteSiac, pendienteEnvio: Boolean): EstiloEstatus {
        if (pendienteEnvio || estado == EstadoReporteSiac.PENDIENTE_ENVIO) {
            return EstiloEstatus(
                etiquetaUi = "Pendiente de envío",
                colorAcentoRes = R.color.status_bermellon,
                colorFondoRes = R.color.status_bermellon_bg,
                iconoRes = R.drawable.ic_cloud_off
            )
        }
        return when (estado) {
            EstadoReporteSiac.NUEVO -> EstiloEstatus(
                etiquetaUi = "Recibido",
                colorAcentoRes = R.color.status_azul,
                colorFondoRes = R.color.status_azul_bg,
                iconoRes = R.drawable.ic_mail_read
            )
            EstadoReporteSiac.EN_PROCESO -> EstiloEstatus(
                etiquetaUi = "En proceso",
                colorAcentoRes = R.color.status_naranja,
                colorFondoRes = R.color.status_naranja_bg,
                iconoRes = R.drawable.ic_hourglass
            )
            EstadoReporteSiac.TERMINADO -> EstiloEstatus(
                etiquetaUi = "Resuelto",
                colorAcentoRes = R.color.status_verde_azulado,
                colorFondoRes = R.color.status_verde_azulado_bg,
                iconoRes = R.drawable.ic_check_circle
            )
            EstadoReporteSiac.NO_PROCEDE -> EstiloEstatus(
                etiquetaUi = "No procede",
                colorAcentoRes = R.color.status_purpura_rojizo,
                colorFondoRes = R.color.status_purpura_rojizo_bg,
                iconoRes = R.drawable.ic_block
            )
            EstadoReporteSiac.PENDIENTE_ENRUTAR -> EstiloEstatus(
                etiquetaUi = EstadoReporteSiac.PENDIENTE_ENRUTAR.etiqueta,
                colorAcentoRes = R.color.estado_gris,
                colorFondoRes = R.color.surface_soft,
                iconoRes = R.drawable.ic_hourglass
            )
            else -> EstiloEstatus(
                etiquetaUi = "Recibido",
                colorAcentoRes = R.color.status_azul,
                colorFondoRes = R.color.status_azul_bg,
                iconoRes = R.drawable.ic_mail_read
            )
        }
    } // Fin de obtenerEstiloEstatus()

    fun formatearFechaMillis(millis: Long): String {
        if (millis <= 0L) return ""
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("es", "MX"))
        return sdf.format(Date(millis))
    } // Fin de formatearFechaMillis()

    fun formatearFechaSiac(fechaCruda: String): String {
        if (fechaCruda.isBlank()) return ""
        return try {
            val limpia = fechaCruda.substringBefore(".")
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            val fecha = parser.parse(limpia) ?: return fechaCruda
            SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("es", "MX")).format(fecha)
        } catch (_: Exception) {
            fechaCruda
        }
    } // Fin de formatearFechaSiac()

    fun hayConexionInternet(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val red = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(red) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } // Fin de hayConexionInternet()

    fun observarConectividad(context: Context): Flow<Boolean> = callbackFlow {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(false)
            close()
            return@callbackFlow
        }

        trySend(hayConexionInternet(context))

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(hayConexionInternet(context))
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val conectado = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                trySend(conectado)
            }
        }

        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
            trySend(hayConexionInternet(context))
        }

        awaitClose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // Ignorar si ya fue desregistrado
            }
        }
    }.distinctUntilChanged() // Fin de observarConectividad()

    // Muestra la tarjeta de error incluida en el layout
    fun mostrarError(
        vistaError: View,
        mensaje: String,
        diagnostico: DiagnosticoSiac? = null,
        titulo: String? = null,
        alReintentar: (() -> Unit)? = null
    ) {
        val tvTituloError = vistaError.findViewById<TextView>(R.id.tvTituloError)
        val tvMensajeError = vistaError.findViewById<TextView>(R.id.tvMensajeError)
        val tvDetalleError = vistaError.findViewById<TextView>(R.id.tvDetalleError)
        val btnReintentar = vistaError.findViewById<Button>(R.id.btnReintentar)

        vistaError.visibility = View.VISIBLE
        if (!titulo.isNullOrBlank()) {
            tvTituloError.text = titulo
        } else {
            tvTituloError.setText(R.string.error_estado_titulo)
        }
        tvMensajeError.text = mensaje

        val detalleTecnico = buildList {
            if (diagnostico?.httpCode != null) add("HTTP ${diagnostico.httpCode}")
            if (!diagnostico?.operacion.isNullOrBlank()) add(diagnostico!!.operacion)
        }.joinToString(" · ")

        if (detalleTecnico.isNotBlank()) {
            tvDetalleError.text = detalleTecnico
            tvDetalleError.visibility = View.VISIBLE
        } else {
            tvDetalleError.visibility = View.GONE
        }

        if (alReintentar != null) {
            btnReintentar.visibility = View.VISIBLE
            btnReintentar.setOnClickListener { alReintentar() }
        } else {
            btnReintentar.visibility = View.GONE
        }
    } // Fin de mostrarError()

    fun ocultarError(vistaError: View) {
        vistaError.visibility = View.GONE
    } // Fin de ocultarError()
} // Fin del objeto UtilidadesUi
