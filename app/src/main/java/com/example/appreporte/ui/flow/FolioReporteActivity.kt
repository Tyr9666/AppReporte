package com.example.appreporte.ui.flow

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.appreporte.MainActivity
import com.example.appreporte.R
import com.example.appreporte.data.model.EstadoReporteSiac
import com.example.appreporte.data.model.ReporteLocal
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.repository.SiacRepository
import com.example.appreporte.data.repository.SiacRepositoryProvider
import com.example.appreporte.util.NotificacionesReporte
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.launch

/**
 * Pantalla final del flujo: muestra el folio SIAC (o el estado pendiente de
 * envío), el detalle del reporte, la línea del tiempo del estatus, el envío
 * manual y el interruptor de notificaciones.
 */
class FolioReporteActivity : BaseReporteActivity() {

    private lateinit var repositorio: SiacRepository
    private lateinit var txtFolioAyuda: TextView
    private lateinit var txtFolioGrande: TextView
    private lateinit var txtEstadoChip: TextView
    private lateinit var cardPendiente: View
    private lateinit var txtPendienteDetalle: TextView
    private lateinit var btnEnviarAhora: MaterialButton
    private lateinit var switchNotificaciones: SwitchMaterial
    private lateinit var layoutTimeline: LinearLayout
    private lateinit var txtDetalleArea: TextView
    private lateinit var txtDetalleUbicacion: TextView
    private lateinit var txtDetallePeticion: TextView
    private lateinit var txtObservaciones: TextView
    private lateinit var llFotosFolio: LinearLayout

    private var idLocal: Long = -1L
    private var folioExtra: String? = null
    private var enviadoExtra: Boolean = false
    private var pendienteEnrutarExtra: Boolean = false
    private var reporte: ReporteLocal? = null
    private var enviando = false
    private var notificado = false

    private val permisoNotificaciones =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            if (concedido) {
                notificado = false
                notificarRegistro()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_folio)
        aplicarInsets(findViewById(R.id.root))
        configurarHeader(
            titulo = "Reporte registrado",
            subtitulo = "Comprobante y seguimiento",
            onRegresar = { irAlInicio() }
        )

        idLocal = intent.getLongExtra(EXTRA_ID_LOCAL, -1L)
        folioExtra = intent.getStringExtra(EXTRA_FOLIO)
        enviadoExtra = intent.getBooleanExtra(EXTRA_ENVIADO_EN_LINEA, false)
        pendienteEnrutarExtra = intent.getBooleanExtra(EXTRA_PENDIENTE_ENRUTAR, false)

        repositorio = SiacRepositoryProvider.obtener(this)

        txtFolioAyuda = findViewById(R.id.txtFolioAyuda)
        txtFolioGrande = findViewById(R.id.txtFolioGrande)
        txtEstadoChip = findViewById(R.id.txtEstadoChip)
        cardPendiente = findViewById(R.id.cardPendiente)
        txtPendienteDetalle = findViewById(R.id.txtPendienteDetalle)
        btnEnviarAhora = findViewById(R.id.btnEnviarAhora)
        switchNotificaciones = findViewById(R.id.switchNotificaciones)
        layoutTimeline = findViewById(R.id.layoutTimeline)
        txtDetalleArea = findViewById(R.id.txtDetalleArea)
        txtDetalleUbicacion = findViewById(R.id.txtDetalleUbicacion)
        txtDetallePeticion = findViewById(R.id.txtDetallePeticion)
        txtObservaciones = findViewById(R.id.txtObservaciones)
        llFotosFolio = findViewById(R.id.llFotosFolio)

        switchNotificaciones.isChecked = NotificacionesReporte.estanActivas(this)
        switchNotificaciones.setOnCheckedChangeListener { _, activo ->
            NotificacionesReporte.configurar(this, activo)
        }

        btnEnviarAhora.setOnClickListener { enviarAhora() }
        findViewById<View>(R.id.btnConsultarEstatus).setOnClickListener { consultarEstatus() }
        findViewById<View>(R.id.btnIrInicio).setOnClickListener { irAlInicio() }

        onBackPressedDispatcher.addCallback(this) { irAlInicio() }

        pedirPermisoNotificaciones()
        cargarReporte()
    }

    private fun cargarReporte() {
        lifecycleScope.launch {
            val desdeRepositorio = if (idLocal > 0) {
                repositorio.obtenerReporteLocal(idLocal)
            } else {
                null
            }
            reporte = desdeRepositorio ?: crearFallback()
            renderReporte()
            notificarRegistro()
        }
    }

    private fun crearFallback(): ReporteLocal {
        val borrador = ReporteFlowSession.borrador
        val pendienteEnvio = !pendienteEnrutarExtra && folioExtra.isNullOrBlank()
        val estado = when {
            pendienteEnrutarExtra -> EstadoReporteSiac.PENDIENTE_ENRUTAR
            pendienteEnvio -> EstadoReporteSiac.PENDIENTE_ENVIO
            else -> EstadoReporteSiac.NUEVO
        }
        val ahora = System.currentTimeMillis()
        return ReporteLocal(
            idLocal = idLocal,
            folio = folioExtra,
            claveArea = borrador.area?.claveArea.orEmpty(),
            nombreArea = borrador.area?.nombreLegible.orEmpty(),
            claveServicio = borrador.servicio?.claveServicio.orEmpty(),
            nombreServicio = borrador.servicio?.servicio.orEmpty(),
            claveColonia = borrador.colonia?.claveColonia.orEmpty(),
            nombreColonia = borrador.colonia?.nombre.orEmpty(),
            calle = borrador.calle,
            numero = borrador.numero,
            entrecalle1 = borrador.entrecalle1,
            entrecalle2 = borrador.entrecalle2,
            peticion = borrador.peticion,
            nombreSolicitante = borrador.nombreSolicitante,
            domicilioSolicitante = borrador.domicilioSolicitante,
            telefono = borrador.telefono,
            mail = borrador.mail,
            fotoUriLocal = FotoReporteHelper.serializar(borrador.fotos),
            latitud = borrador.latitud,
            longitud = borrador.longitud,
            estado = estado,
            estatusTexto = estado.etiqueta,
            observaciones = "",
            fechaCaptura = "",
            fechaModificacion = "",
            pendienteEnvio = pendienteEnvio,
            ultimoHttpCode = if (enviadoExtra) 200 else null,
            ultimoDetalleDiagnostico = null,
            creadoEnMillis = ahora,
            actualizadoEnMillis = ahora
        )
    }

    private fun renderReporte() {
        val actual = reporte ?: return
        val pendienteEnrutar = actual.estado == EstadoReporteSiac.PENDIENTE_ENRUTAR || pendienteEnrutarExtra
        val pendienteEnvio = !pendienteEnrutar && (actual.pendienteEnvio || actual.folio.isNullOrBlank())

        when {
            pendienteEnrutar -> {
                txtFolioAyuda.text = "REPORTE RECIBIDO"
                txtFolioGrande.text = "Pendiente de enrutar"
            }
            actual.folio.isNullOrBlank() -> {
                txtFolioAyuda.text = "FOLIO PENDIENTE"
                txtFolioGrande.text = "Pendiente de asignar"
            }
            else -> {
                txtFolioAyuda.text = "FOLIO SIAC"
                txtFolioGrande.text = actual.folio
            }
        }

        EstadoUi.aplicarChip(txtEstadoChip, actual.estado)

        cardPendiente.visibility = if (pendienteEnrutar || pendienteEnvio) View.VISIBLE else View.GONE
        btnEnviarAhora.visibility = if (pendienteEnvio) View.VISIBLE else View.GONE
        findViewById<View>(R.id.btnConsultarEstatus).visibility =
            if (pendienteEnrutar) View.GONE else View.VISIBLE
        if (pendienteEnrutar) {
            txtPendienteDetalle.text =
                "Recibimos tu reporte y lo turnaremos a la dependencia correspondiente"
        } else if (pendienteEnvio) {
            txtPendienteDetalle.text =
                "El reporte se guardó en este dispositivo y se enviará automáticamente al recuperar internet."
        }

        EstadoUi.renderTimeline(layoutTimeline, actual.estado)

        val areaServicio = listOf(actual.nombreArea, actual.nombreServicio)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
        txtDetalleArea.text = areaServicio.ifBlank { "Sin clasificación" }

        val via = listOf(actual.calle, actual.numero)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val entre = listOf(actual.entrecalle1, actual.entrecalle2)
            .filter { it.isNotBlank() }
            .joinToString(" y ")
        val base = listOf(via, actual.nombreColonia)
            .filter { it.isNotBlank() }
            .joinToString(", ")
        txtDetalleUbicacion.text = when {
            base.isBlank() -> "Sin ubicación"
            entre.isBlank() -> base
            else -> "$base (entre $entre)"
        }

        txtDetallePeticion.text = actual.peticion.ifBlank { "Sin descripción" }
        txtObservaciones.text = actual.observaciones.ifBlank {
            "Sin observaciones de la dependencia."
        }

        FotosRenderer.render(
            llFotosFolio,
            FotoReporteHelper.deserializar(actual.fotoUriLocal)
        )
    }

    private fun notificarRegistro() {
        val actual = reporte ?: return
        if (notificado) return
        notificado = true
        val pendienteEnrutar = actual.estado == EstadoReporteSiac.PENDIENTE_ENRUTAR || pendienteEnrutarExtra
        when {
            pendienteEnrutar -> {
                NotificacionesReporte.notificar(
                    this,
                    2004,
                    "Reporte recibido",
                    "Recibimos tu reporte y lo turnaremos a la dependencia correspondiente."
                )
            }
            !actual.folio.isNullOrBlank() -> {
                NotificacionesReporte.notificar(
                    this,
                    2001,
                    "Reporte registrado",
                    "Tu reporte se registró correctamente con folio ${actual.folio}."
                )
            }
            else -> {
                NotificacionesReporte.notificar(
                    this,
                    2002,
                    "Reporte guardado",
                    "Tu reporte quedó pendiente de envío y se enviará al recuperar internet."
                )
            }
        }
    }

    private fun enviarAhora() {
        val actual = reporte ?: return
        if (enviando) return

        enviando = true
        btnEnviarAhora.isEnabled = false
        btnEnviarAhora.text = "Enviando…"

        lifecycleScope.launch {
            when (val resultado = repositorio.enviarReportePendiente(actual.idLocal)) {
                is ResultadoSiac.Exito -> {
                    val nuevoFolio = resultado.datos.folio
                    reporte = repositorio.obtenerReporteLocal(actual.idLocal) ?: actual.copy(
                        folio = nuevoFolio,
                        estado = EstadoReporteSiac.NUEVO,
                        estatusTexto = EstadoReporteSiac.NUEVO.etiqueta,
                        pendienteEnvio = false
                    )
                    renderReporte()
                    snack(
                        if (!nuevoFolio.isNullOrBlank()) {
                            "Reporte enviado con folio $nuevoFolio."
                        } else {
                            "El reporte ya estaba registrado."
                        }
                    )
                    NotificacionesReporte.notificar(
                        this@FolioReporteActivity,
                        2003,
                        "Reporte enviado",
                        "Tu reporte se envió a SIAC" +
                            if (!nuevoFolio.isNullOrBlank()) " con folio $nuevoFolio." else "."
                    )
                }
                is ResultadoSiac.Error -> {
                    snack("No se pudo enviar: ${resultado.mensaje}")
                }
            }
            enviando = false
            btnEnviarAhora.isEnabled = true
            btnEnviarAhora.text = "Enviar ahora"
        }
    }

    private fun consultarEstatus() {
        val actual = reporte ?: return
        val folioActual = actual.folio
        if (folioActual.isNullOrBlank()) {
            snack("El reporte aún no tiene folio porque sigue pendiente de envío.")
            return
        }

        lifecycleScope.launch {
            when (val resultado = repositorio.consultarEstatusPorFolio(folioActual)) {
                is ResultadoSiac.Exito -> {
                    val estatus = resultado.datos
                    val base = repositorio.obtenerReporteLocal(actual.idLocal) ?: actual
                    reporte = base.copy(
                        folio = estatus.folio.ifBlank { base.folio },
                        estado = estatus.estado,
                        estatusTexto = estatus.estatusTexto,
                        observaciones = estatus.observaciones,
                        fechaCaptura = estatus.fechaCaptura.ifBlank { base.fechaCaptura },
                        fechaModificacion = estatus.fechaModificacion.ifBlank {
                            base.fechaModificacion
                        },
                        pendienteEnvio = false
                    )
                    renderReporte()
                    snack("Estatus actualizado: ${EstadoUi.nombreEstado(estatus.estado)}.")
                }
                is ResultadoSiac.Error -> {
                    snack("No se pudo consultar el estatus: ${resultado.mensaje}")
                }
            }
        }
    }

    private fun pedirPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun irAlInicio() {
        ReporteFlowSession.limpiar()
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        finish()
    }

    companion object {
        const val EXTRA_ID_LOCAL = "extra_id_local"
        const val EXTRA_FOLIO = "extra_folio"
        const val EXTRA_ENVIADO_EN_LINEA = "extra_enviado_en_linea"
        const val EXTRA_PENDIENTE_ENRUTAR = "extra_pendiente_enrutar"
    }
}
