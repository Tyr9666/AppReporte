package com.example.appreporte.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.appreporte.R
import com.example.appreporte.data.model.EstadoReporteSiac
import com.example.appreporte.data.model.ReporteLocal
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.repository.SiacRepositoryImpl
import com.example.appreporte.ui.navigation.AppNavigator
import com.example.appreporte.ui.util.UtilidadesUi
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.launch

class DetalleIncidenciaFragment : Fragment() {

    private val repositorio by lazy { SiacRepositoryImpl.getInstance(requireContext()) }

    private var idReporteLocal: Long = 0L
    private var reporteActual: ReporteLocal? = null
    private var hayConexion: Boolean = true

    // Controles de la vista
    private lateinit var toolbarDetalle: MaterialToolbar
    private lateinit var pbCargandoDetalle: ProgressBar
    private lateinit var vistaErrorDetalle: View

    private lateinit var cardEncabezadoFolio: MaterialCardView
    private lateinit var tvFolioNumero: TextView
    private lateinit var cardEstatusDetalle: MaterialCardView
    private lateinit var ivEstatusDetalle: ImageView
    private lateinit var tvEstatusDetalle: TextView
    private lateinit var tvDetalleArea: TextView
    private lateinit var tvDetalleServicio: TextView

    private lateinit var cardAlertaSinConexion: MaterialCardView
    private lateinit var btnEnviarAhora: Button
    private lateinit var btnActivarNotificaciones: Button

    // Controles de la linea del tiempo
    private lateinit var puntoPaso0: View
    private lateinit var lineaPaso0: View
    private lateinit var tvPaso0Titulo: TextView
    private lateinit var tvPaso0Desc: TextView

    private lateinit var puntoPaso1: View
    private lateinit var lineaPaso1: View
    private lateinit var tvPaso1Titulo: TextView
    private lateinit var tvPaso1Desc: TextView

    private lateinit var puntoPaso2: View
    private lateinit var lineaPaso2: View
    private lateinit var tvPaso2Titulo: TextView
    private lateinit var tvPaso2Desc: TextView

    private lateinit var puntoPaso3: View
    private lateinit var tvPaso3Titulo: TextView
    private lateinit var tvPaso3Desc: TextView

    // Controles de descripcion, ubicacion, observaciones y diagnostico
    private lateinit var tvDetalleDescripcion: TextView
    private lateinit var layoutDetalleUbicacion: LinearLayout
    private lateinit var tvDetalleDireccion: TextView
    private lateinit var tvDetalleEntreCalles: TextView
    private lateinit var layoutObservacionesMunicipio: LinearLayout
    private lateinit var tvDetalleObservaciones: TextView
    private lateinit var imgFotoEvidencia: ImageView

    private lateinit var cardDiagnosticoSiac: MaterialCardView
    private lateinit var tvDiagnosticoHttp: TextView
    private lateinit var tvDiagnosticoDetalle: TextView

    private lateinit var btnActualizarDetalle: Button
    private lateinit var btnIrInicio: Button

    private val permisoNotifLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (isAdded && view != null) {
            actualizarBotonNotificaciones()
            val mensaje = if (concedido) {
                "Notificaciones activadas."
            } else {
                "Puedes activar las notificaciones más adelante desde Ajustes."
            }
            Toast.makeText(requireContext(), mensaje, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        idReporteLocal = arguments?.getLong(ARG_ID_LOCAL, 0L) ?: 0L
    } // Fin del onCreate

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_detalle_incidencia, container, false)
    } // Fin del onCreateView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Referencias a los controles
        toolbarDetalle = view.findViewById(R.id.toolbarDetalle)
        pbCargandoDetalle = view.findViewById(R.id.pbCargandoDetalle)
        vistaErrorDetalle = view.findViewById(R.id.vistaErrorDetalle)

        cardEncabezadoFolio = view.findViewById(R.id.cardEncabezadoFolio)
        tvFolioNumero = view.findViewById(R.id.tvFolioNumero)
        cardEstatusDetalle = view.findViewById(R.id.cardEstatusDetalle)
        ivEstatusDetalle = view.findViewById(R.id.ivEstatusDetalle)
        tvEstatusDetalle = view.findViewById(R.id.tvEstatusDetalle)
        tvDetalleArea = view.findViewById(R.id.tvDetalleArea)
        tvDetalleServicio = view.findViewById(R.id.tvDetalleServicio)

        cardAlertaSinConexion = view.findViewById(R.id.cardAlertaSinConexion)
        btnEnviarAhora = view.findViewById(R.id.btnEnviarAhora)
        btnActivarNotificaciones = view.findViewById(R.id.btnActivarNotificaciones)

        puntoPaso0 = view.findViewById(R.id.puntoPaso0)
        lineaPaso0 = view.findViewById(R.id.lineaPaso0)
        tvPaso0Titulo = view.findViewById(R.id.tvPaso0Titulo)
        tvPaso0Desc = view.findViewById(R.id.tvPaso0Desc)

        puntoPaso1 = view.findViewById(R.id.puntoPaso1)
        lineaPaso1 = view.findViewById(R.id.lineaPaso1)
        tvPaso1Titulo = view.findViewById(R.id.tvPaso1Titulo)
        tvPaso1Desc = view.findViewById(R.id.tvPaso1Desc)

        puntoPaso2 = view.findViewById(R.id.puntoPaso2)
        lineaPaso2 = view.findViewById(R.id.lineaPaso2)
        tvPaso2Titulo = view.findViewById(R.id.tvPaso2Titulo)
        tvPaso2Desc = view.findViewById(R.id.tvPaso2Desc)

        puntoPaso3 = view.findViewById(R.id.puntoPaso3)
        tvPaso3Titulo = view.findViewById(R.id.tvPaso3Titulo)
        tvPaso3Desc = view.findViewById(R.id.tvPaso3Desc)

        tvDetalleDescripcion = view.findViewById(R.id.tvDetalleDescripcion)
        layoutDetalleUbicacion = view.findViewById(R.id.layoutDetalleUbicacion)
        tvDetalleDireccion = view.findViewById(R.id.tvDetalleDireccion)
        tvDetalleEntreCalles = view.findViewById(R.id.tvDetalleEntreCalles)
        layoutObservacionesMunicipio = view.findViewById(R.id.layoutObservacionesMunicipio)
        tvDetalleObservaciones = view.findViewById(R.id.tvDetalleObservaciones)
        imgFotoEvidencia = view.findViewById(R.id.imgFotoEvidencia)

        cardDiagnosticoSiac = view.findViewById(R.id.cardDiagnosticoSiac)
        tvDiagnosticoHttp = view.findViewById(R.id.tvDiagnosticoHttp)
        tvDiagnosticoDetalle = view.findViewById(R.id.tvDiagnosticoDetalle)

        btnActualizarDetalle = view.findViewById(R.id.btnActualizarDetalle)
        btnIrInicio = view.findViewById(R.id.btnIrInicio)

        // Eventos de la barra superior
        toolbarDetalle.setNavigationOnClickListener {
            (activity as? AppNavigator)?.regresar()
        }

        toolbarDetalle.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_actualizar) {
                refrescarOReenviarReporte()
                true
            } else {
                false
            }
        }

        // Eventos de los botones
        btnEnviarAhora.setOnClickListener {
            refrescarOReenviarReporte()
        }

        btnActualizarDetalle.setOnClickListener {
            refrescarOReenviarReporte()
        }

        btnIrInicio.setOnClickListener {
            (activity as? AppNavigator)?.abrirInicio(limpiarPila = true)
        }

        btnActivarNotificaciones.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permisoNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        actualizarBotonNotificaciones()
        observarReporteYConexion()
    } // Fin del onViewCreated

    private fun observarReporteYConexion() {
        pbCargandoDetalle.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    UtilidadesUi.observarConectividad(requireContext()).collect { conectado ->
                        hayConexion = conectado
                        reporteActual?.let { cargarDatosReporte(it) }
                    }
                }

                launch {
                    repositorio.reportesLocales.collect { lista ->
                        val encontrado = lista.firstOrNull { it.idLocal == idReporteLocal }
                            ?: repositorio.obtenerReporteLocal(idReporteLocal)

                        pbCargandoDetalle.visibility = View.GONE
                        if (encontrado != null) {
                            reporteActual = encontrado
                            cargarDatosReporte(encontrado)
                        } else {
                            UtilidadesUi.mostrarError(
                                vistaError = vistaErrorDetalle,
                                mensaje = "No se encontró el reporte solicitado en la base de datos local.",
                                titulo = "Reporte no disponible",
                                alReintentar = { (activity as? AppNavigator)?.regresar() }
                            )
                        }
                    }
                }
            }
        }
    } // Fin de observarReporteYConexion()

    private fun cargarDatosReporte(rep: ReporteLocal) {
        val ctx = requireContext()
        val estilo = UtilidadesUi.obtenerEstiloEstatus(rep.estado, rep.pendienteEnvio)

        // Encabezado del folio y estatus
        tvFolioNumero.text = when {
            !rep.folio.isNullOrBlank() -> "#${rep.folio}"
            rep.estado == EstadoReporteSiac.PENDIENTE_ENRUTAR -> "Pendiente de enrutar"
            else -> getString(R.string.folio_pendiente_asignar)
        }
        cardEncabezadoFolio.strokeColor = ContextCompat.getColor(ctx, estilo.colorAcentoRes)

        tvEstatusDetalle.text = estilo.etiquetaUi
        ivEstatusDetalle.setImageResource(estilo.iconoRes)
        cardEstatusDetalle.setCardBackgroundColor(ContextCompat.getColor(ctx, estilo.colorFondoRes))
        cardEstatusDetalle.strokeColor = ContextCompat.getColor(ctx, estilo.colorAcentoRes)

        tvDetalleArea.text = rep.nombreArea.ifBlank { "Atención Ciudadana SIAC" }
        tvDetalleServicio.text = rep.nombreServicio.ifBlank { "Servicio municipal" }

        // Alerta cuando el reporte esta pendiente sin conexion
        if (rep.pendienteEnvio || rep.estado == EstadoReporteSiac.PENDIENTE_ENVIO) {
            cardAlertaSinConexion.visibility = View.VISIBLE
            btnEnviarAhora.visibility = if (hayConexion) View.VISIBLE else View.GONE
        } else {
            cardAlertaSinConexion.visibility = View.GONE
        }
        btnActualizarDetalle.visibility =
            if (rep.estado == EstadoReporteSiac.PENDIENTE_ENRUTAR) View.GONE else View.VISIBLE

        // Linea del tiempo del estatus
        actualizarLineaTiempo(rep)

        // Descripcion, ubicacion, observaciones y foto
        tvDetalleDescripcion.text = rep.peticion.ifBlank { "Sin descripción registrada." }

        val calleNumero = listOf(rep.calle.trim(), rep.numero.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        val colonia = rep.nombreColonia.trim().takeIf { it.isNotEmpty() }?.let { "Col. $it" }.orEmpty()
        val direccionCompleta = listOf(calleNumero, colonia)
            .filter { it.isNotEmpty() }
            .joinToString(", ")

        if (direccionCompleta.isNotEmpty()) {
            layoutDetalleUbicacion.visibility = View.VISIBLE
            tvDetalleDireccion.text = direccionCompleta
        } else {
            layoutDetalleUbicacion.visibility = View.GONE
        }

        val entreCalles = listOf(rep.entrecalle1.trim(), rep.entrecalle2.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" y ")
        if (entreCalles.isNotEmpty()) {
            tvDetalleEntreCalles.text = "Entre calles: $entreCalles"
            tvDetalleEntreCalles.visibility = View.VISIBLE
        } else {
            tvDetalleEntreCalles.visibility = View.GONE
        }

        if (rep.observaciones.isNotBlank()) {
            layoutObservacionesMunicipio.visibility = View.VISIBLE
            tvDetalleObservaciones.text = rep.observaciones
        } else {
            layoutObservacionesMunicipio.visibility = View.GONE
        }

        if (!rep.fotoUriLocal.isNullOrBlank()) {
            try {
                imgFotoEvidencia.setImageURI(Uri.parse(rep.fotoUriLocal))
                imgFotoEvidencia.visibility = View.VISIBLE
            } catch (_: Exception) {
                imgFotoEvidencia.visibility = View.GONE
            }
        } else {
            imgFotoEvidencia.visibility = View.GONE
        }

        // Diagnostico tecnico SIAC
        val tieneDiagnostico = rep.ultimoHttpCode != null || !rep.ultimoDetalleDiagnostico.isNullOrBlank()
        if (tieneDiagnostico) {
            cardDiagnosticoSiac.visibility = View.VISIBLE
            if (rep.ultimoHttpCode != null) {
                tvDiagnosticoHttp.text = "Último código HTTP: ${rep.ultimoHttpCode}"
                tvDiagnosticoHttp.visibility = View.VISIBLE
            } else {
                tvDiagnosticoHttp.visibility = View.GONE
            }
            if (!rep.ultimoDetalleDiagnostico.isNullOrBlank()) {
                tvDiagnosticoDetalle.text = "Detalle: ${rep.ultimoDetalleDiagnostico}"
                tvDiagnosticoDetalle.visibility = View.VISIBLE
            } else {
                tvDiagnosticoDetalle.visibility = View.GONE
            }
        } else {
            cardDiagnosticoSiac.visibility = View.GONE
        }
    } // Fin de cargarDatosReporte()

    private fun actualizarLineaTiempo(rep: ReporteLocal) {
        val esPendienteEnrutar = rep.estado == EstadoReporteSiac.PENDIENTE_ENRUTAR
        val esPendiente = rep.pendienteEnvio || rep.estado == EstadoReporteSiac.PENDIENTE_ENVIO
        val esNoProcede = rep.estado == EstadoReporteSiac.NO_PROCEDE
        val nivel = when {
            esPendienteEnrutar -> 0
            esPendiente -> 0
            rep.estado == EstadoReporteSiac.NUEVO -> 1
            rep.estado == EstadoReporteSiac.EN_PROCESO -> 2
            rep.estado == EstadoReporteSiac.TERMINADO || esNoProcede -> 3
            else -> 1
        }

        val fechaLocal = UtilidadesUi.formatearFechaMillis(rep.creadoEnMillis)
        val fechaCaptura = UtilidadesUi.formatearFechaSiac(rep.fechaCaptura)
        val fechaMod = UtilidadesUi.formatearFechaSiac(rep.fechaModificacion)

        // Paso 0: Pendiente de envio o recibido pendiente de enrutar
        tvPaso0Desc.text = when {
            esPendienteEnrutar -> "Recibido el $fechaLocal. Pendiente de enrutar a la dependencia."
            esPendiente -> "Capturado el $fechaLocal. En espera de conexión a internet."
            else -> "Capturado el $fechaLocal y enviado al servidor SIAC."
        }
        pintarNodo(
            punto = puntoPaso0,
            linea = lineaPaso0,
            titulo = tvPaso0Titulo,
            colorRes = if (esPendienteEnrutar) R.color.estado_gris else R.color.status_bermellon,
            activo = true,
            lineaActiva = !esPendiente && !esPendienteEnrutar
        )

        // Paso 1: Recibido
        tvPaso1Desc.text = when {
            esPendienteEnrutar -> "Se turnará a la dependencia correspondiente."
            nivel >= 1 && fechaCaptura.isNotBlank() -> "Registrado en SIAC · $fechaCaptura"
            nivel >= 1 -> "Registrado en el SIAC con folio oficial."
            else -> "Se asignará un folio al conectarse."
        }
        pintarNodo(
            punto = puntoPaso1,
            linea = lineaPaso1,
            titulo = tvPaso1Titulo,
            colorRes = R.color.status_azul,
            activo = nivel >= 1,
            lineaActiva = nivel >= 2
        )

        // Paso 2: En proceso
        tvPaso2Desc.text = if (nivel >= 2) {
            fechaMod.ifBlank { "En atención por la dirección responsable." }
        } else {
            "En espera de asignación de cuadrilla o inspección."
        }
        pintarNodo(
            punto = puntoPaso2,
            linea = lineaPaso2,
            titulo = tvPaso2Titulo,
            colorRes = R.color.status_naranja,
            activo = nivel >= 2,
            lineaActiva = nivel >= 3
        )

        // Paso 3: Resuelto o No procede
        if (esNoProcede) {
            tvPaso3Titulo.text = "No procede"
            tvPaso3Desc.text = listOf(fechaMod, rep.observaciones)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
                .ifBlank { "El área determinó que la solicitud no procede." }
            pintarNodo(
                punto = puntoPaso3,
                linea = null,
                titulo = tvPaso3Titulo,
                colorRes = R.color.status_purpura_rojizo,
                activo = true,
                lineaActiva = false
            )
        } else {
            tvPaso3Titulo.text = "Resuelto"
            tvPaso3Desc.text = if (nivel >= 3) {
                listOf(fechaMod, rep.observaciones)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                    .ifBlank { "Incidencia terminada." }
            } else {
                "Pendiente de conclusión por el área municipal."
            }
            pintarNodo(
                punto = puntoPaso3,
                linea = null,
                titulo = tvPaso3Titulo,
                colorRes = R.color.status_verde_azulado,
                activo = nivel >= 3,
                lineaActiva = false
            )
        }
    } // Fin de actualizarLineaTiempo()

    private fun pintarNodo(
        punto: View,
        linea: View?,
        titulo: TextView,
        @ColorRes colorRes: Int,
        activo: Boolean,
        lineaActiva: Boolean
    ) {
        val ctx = requireContext()
        val colorPunto = ContextCompat.getColor(
            ctx,
            if (activo) colorRes else R.color.outline_soft
        )
        val circulo = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(colorPunto)
        }
        punto.background = circulo

        titulo.setTextColor(
            ContextCompat.getColor(
                ctx,
                if (activo) R.color.negro_accesible else R.color.gris_pizarra
            )
        )

        linea?.setBackgroundColor(
            ContextCompat.getColor(
                ctx,
                if (lineaActiva) colorRes else R.color.outline_soft
            )
        )
    } // Fin de pintarNodo()

    private fun refrescarOReenviarReporte() {
        val rep = reporteActual ?: return
        if (rep.estado == EstadoReporteSiac.PENDIENTE_ENRUTAR) {
            Toast.makeText(
                requireContext(),
                "Recibido, pendiente de enrutar.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        UtilidadesUi.ocultarError(vistaErrorDetalle)
        btnActualizarDetalle.isEnabled = false
        btnEnviarAhora.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
            if (rep.pendienteEnvio || rep.folio.isNullOrBlank()) {
                when (val res = repositorio.enviarReportePendiente(rep.idLocal)) {
                    is ResultadoSiac.Exito -> {
                        if (isAdded) {
                            val msg = if (res.datos.enviadoEnLinea) {
                                "Reporte enviado con éxito. Folio #${res.datos.folio}"
                            } else {
                                "Sigue sin conexión; el reporte continúa resguardado."
                            }
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                    is ResultadoSiac.Error -> {
                        if (isAdded && view != null) {
                            UtilidadesUi.mostrarError(
                                vistaError = vistaErrorDetalle,
                                mensaje = res.mensaje,
                                diagnostico = res.diagnostico,
                                titulo = "No se pudo enviar el reporte pendiente",
                                alReintentar = { refrescarOReenviarReporte() }
                            )
                        }
                    }
                }
            } else {
                when (val res = repositorio.consultarEstatusPorFolio(rep.folio, guardarEnHistorial = true)) {
                    is ResultadoSiac.Exito -> {
                        if (isAdded) {
                            Toast.makeText(
                                requireContext(),
                                "Estatus actualizado: ${res.datos.estatusTexto}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    is ResultadoSiac.Error -> {
                        if (isAdded && view != null) {
                            UtilidadesUi.mostrarError(
                                vistaError = vistaErrorDetalle,
                                mensaje = res.mensaje,
                                diagnostico = res.diagnostico,
                                titulo = "No se pudo consultar el estatus del folio #${rep.folio}",
                                alReintentar = { refrescarOReenviarReporte() }
                            )
                        }
                    }
                }
            }

            if (isAdded && view != null) {
                btnActualizarDetalle.isEnabled = true
                btnEnviarAhora.isEnabled = true
            }
        }
    } // Fin de refrescarOReenviarReporte()

    private fun actualizarBotonNotificaciones() {
        val concedido = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        btnActivarNotificaciones.visibility = if (concedido) View.GONE else View.VISIBLE
    } // Fin de actualizarBotonNotificaciones()

    companion object {
        private const val ARG_ID_LOCAL = "arg_id_local"

        fun nuevaInstancia(idLocal: Long): DetalleIncidenciaFragment {
            return DetalleIncidenciaFragment().apply {
                arguments = bundleOf(ARG_ID_LOCAL to idLocal)
            }
        }
    }
} // Fin de la clase
