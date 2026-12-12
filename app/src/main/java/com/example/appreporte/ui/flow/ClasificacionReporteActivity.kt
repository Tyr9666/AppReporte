package com.example.appreporte.ui.flow

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.example.appreporte.R
import com.example.appreporte.data.model.AreaSiac
import com.example.appreporte.data.model.ReporteSiacRequest
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.model.ServicioSiac
import com.example.appreporte.data.repository.JumapaDetector
import com.example.appreporte.data.repository.SiacRepository
import com.example.appreporte.data.repository.SiacRepositoryProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import kotlinx.coroutines.launch

/**
 * Paso 4 del flujo: confirma la clasificación SIAC y registra el reporte.
 */
class ClasificacionReporteActivity : BaseReporteActivity() {

    private lateinit var repositorio: SiacRepository
    private lateinit var actvArea: MaterialAutoCompleteTextView
    private lateinit var actvServicio: MaterialAutoCompleteTextView
    private lateinit var cardAvisoJumapa: View
    private lateinit var btnConfirmar: MaterialButton
    private lateinit var llFotos: LinearLayout

    private var areas: List<AreaSiac> = emptyList()
    private var servicios: List<ServicioSiac> = emptyList()
    private var areaSeleccionada: AreaSiac? = null
    private var servicioSeleccionado: ServicioSiac? = null
    private var enviando = false

    private val borrador get() = ReporteFlowSession.borrador

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_clasificacion)
        aplicarInsets(findViewById(R.id.root))
        configurarHeader(
            titulo = "Confirmar clasificación",
            subtitulo = "Paso 4 de 4 · Revisa y envía tu reporte"
        )

        repositorio = SiacRepositoryProvider.obtener(this)

        actvArea = findViewById(R.id.actvAreaClasif)
        actvServicio = findViewById(R.id.actvServicioClasif)
        cardAvisoJumapa = findViewById(R.id.cardAvisoJumapa)
        btnConfirmar = findViewById(R.id.btnConfirmarEnvio)
        llFotos = findViewById(R.id.llFotosClasif)

        findViewById<TextView>(R.id.txtResumenUbicacion).text =
            borrador.direccionCompleta().ifBlank { "Sin ubicación capturada" }
        findViewById<TextView>(R.id.txtResumenPeticion).text =
            borrador.peticion.ifBlank { "Sin descripción" }

        actvServicio.isEnabled = false
        renderFotos()

        actvArea.setOnItemClickListener { _, _, posicion, _ ->
            areas.getOrNull(posicion)?.let { seleccionarArea(it) }
        }
        actvServicio.setOnItemClickListener { _, _, posicion, _ ->
            servicios.getOrNull(posicion)?.let { seleccionarServicio(it) }
        }

        btnConfirmar.setOnClickListener { confirmarEnvio() }
        findViewById<View>(R.id.btnRegresarCaptura).setOnClickListener { finish() }

        actualizarAvisoJumapa()
        cargarAreas()

        if (intent.getBooleanExtra(EXTRA_ENVIAR_DIRECTO, false)) {
            snack("Revisa la clasificación y confirma el envío.")
        }
    }

    private fun renderFotos() {
        FotosRenderer.render(llFotos, borrador.fotos)
    }

    private fun cargarAreas() {
        lifecycleScope.launch {
            when (val resultado = repositorio.obtenerAreas()) {
                is ResultadoSiac.Exito -> {
                    areas = resultado.datos
                    actvArea.setAdapter(
                        ArrayAdapter(
                            this@ClasificacionReporteActivity,
                            android.R.layout.simple_list_item_1,
                            areas.map { "${it.claveArea} · ${it.nombreLegible}" }
                        )
                    )

                    val actual = borrador.area
                    val indice = areas.indexOfFirst { it.claveArea == actual?.claveArea }
                    if (indice >= 0) {
                        val area = areas[indice]
                        areaSeleccionada = area
                        actvArea.setText("${area.claveArea} · ${area.nombreLegible}", false)
                        actualizarAvisoJumapa()
                        cargarServicios(area.claveArea, preseleccionar = true)
                    }
                }
                is ResultadoSiac.Error -> {
                    snack("No se pudieron cargar las áreas: ${resultado.mensaje}")
                }
            }
        }
    }

    private fun seleccionarArea(area: AreaSiac) {
        areaSeleccionada = area
        servicioSeleccionado = null
        servicios = emptyList()
        borrador.area = area
        borrador.servicio = null

        actvArea.setText("${area.claveArea} · ${area.nombreLegible}", false)
        actvServicio.setText("", false)
        actvServicio.isEnabled = false

        actualizarAvisoJumapa()
        cargarServicios(area.claveArea, preseleccionar = false)
    }

    private fun cargarServicios(claveArea: String, preseleccionar: Boolean) {
        lifecycleScope.launch {
            when (val resultado = repositorio.obtenerServiciosPorArea(claveArea)) {
                is ResultadoSiac.Exito -> {
                    servicios = resultado.datos
                    actvServicio.isEnabled = servicios.isNotEmpty()
                    actvServicio.setAdapter(
                        ArrayAdapter(
                            this@ClasificacionReporteActivity,
                            android.R.layout.simple_list_item_1,
                            servicios.map { "${it.claveServicio} · ${it.servicio}" }
                        )
                    )

                    if (preseleccionar) {
                        val actual = borrador.servicio
                        val indice = servicios.indexOfFirst {
                            it.claveServicio == actual?.claveServicio
                        }
                        if (indice >= 0) {
                            seleccionarServicio(servicios[indice])
                        }
                    }

                    if (servicios.isEmpty()) {
                        snack("El área seleccionada no tiene servicios disponibles.")
                    }
                }
                is ResultadoSiac.Error -> {
                    snack("No se pudieron cargar los servicios: ${resultado.mensaje}")
                }
            }
        }
    }

    private fun seleccionarServicio(servicio: ServicioSiac) {
        servicioSeleccionado = servicio
        borrador.servicio = servicio
        actvServicio.setText("${servicio.claveServicio} · ${servicio.servicio}", false)
    }

    private fun esJumapa(): Boolean {
        val area = areaSeleccionada
        return (area != null && JumapaDetector.esAreaJumapa(area.nombreLegible)) ||
            repositorio.esIncidenciaJumapa(borrador.peticion)
    }

    private fun actualizarAvisoJumapa() {
        val jumapa = esJumapa()
        cardAvisoJumapa.visibility = if (jumapa) View.VISIBLE else View.GONE
        btnConfirmar.isEnabled = !jumapa && !enviando
    }

    private fun confirmarEnvio() {
        if (enviando) return

        if (esJumapa()) {
            mostrarAvisoJumapa()
            return
        }

        val area = areaSeleccionada
        if (area == null) {
            snack("Selecciona el área municipal.")
            return
        }
        val servicio = servicioSeleccionado
        if (servicio == null) {
            snack("Selecciona el servicio a reportar.")
            return
        }
        val colonia = borrador.colonia
        if (colonia == null) {
            snack("Falta la colonia del reporte. Regresa a ubicación.")
            return
        }
        if (borrador.calle.isBlank()) {
            snack("Falta la calle del reporte. Regresa a ubicación.")
            return
        }
        if (borrador.peticion.isBlank()) {
            snack("Falta la descripción del reporte. Regresa a captura.")
            return
        }

        val request = ReporteSiacRequest(
            claveServicio = servicio.claveServicio,
            claveColonia = colonia.claveColonia,
            calle = borrador.calle,
            numero = borrador.numero.ifBlank { "S/N" },
            entrecalle1 = borrador.entrecalle1,
            entrecalle2 = borrador.entrecalle2,
            peticion = borrador.peticion,
            nombreSolicitante = borrador.nombreSolicitante.ifBlank { "Ciudadano" },
            domicilioSolicitante = borrador.domicilioSolicitante.ifBlank { "Celaya, Guanajuato" },
            telefono = borrador.telefono,
            mail = borrador.mail,
            claveArea = area.claveArea,
            nombreArea = area.nombreLegible,
            nombreServicio = servicio.servicio,
            nombreColonia = colonia.nombre,
            fotoUriLocal = FotoReporteHelper.serializar(borrador.fotos),
            latitud = borrador.latitud,
            longitud = borrador.longitud
        )

        enviando = true
        btnConfirmar.isEnabled = false
        btnConfirmar.text = "Enviando…"

        lifecycleScope.launch {
            when (val resultado = repositorio.registrarReporte(request, guardarOfflineSiFalla = true)) {
                is ResultadoSiac.Exito -> {
                    val datos = resultado.datos
                    startActivity(
                        Intent(
                            this@ClasificacionReporteActivity,
                            FolioReporteActivity::class.java
                        )
                            .putExtra(FolioReporteActivity.EXTRA_ID_LOCAL, datos.idLocal)
                            .putExtra(FolioReporteActivity.EXTRA_FOLIO, datos.folio)
                            .putExtra(FolioReporteActivity.EXTRA_ENVIADO_EN_LINEA, datos.enviadoEnLinea)
                    )
                    finish()
                }
                is ResultadoSiac.Error -> {
                    enviando = false
                    btnConfirmar.isEnabled = true
                    btnConfirmar.text = "Confirmar y enviar"
                    snack("No se pudo registrar el reporte: ${resultado.mensaje}")
                }
            }
        }
    }

    private fun mostrarAvisoJumapa() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Este reporte corresponde a JUMAPA")
            .setMessage(
                "Los problemas de agua potable, fugas, medidores y drenaje se atienden " +
                    "en la ventanilla virtual de JUMAPA. No se registrarán como reporte SIAC."
            )
            .setPositiveButton("Ir al portal") { _, _ -> abrirJumapa() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun abrirJumapa() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repositorio.jumapaPortalUrl)))
        } catch (_: Exception) {
            snack("No se encontró una aplicación para abrir el portal de JUMAPA.")
        }
    }

    companion object {
        const val EXTRA_ENVIAR_DIRECTO = "extra_enviar_directo"
    }
}
