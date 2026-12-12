package com.example.appreporte

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.example.appreporte.data.model.AreaSiac
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.model.ServicioSiac
import com.example.appreporte.data.repository.JumapaDetector
import com.example.appreporte.data.repository.SiacRepository
import com.example.appreporte.data.repository.SiacRepositoryProvider
import com.example.appreporte.ui.flow.BaseReporteActivity
import com.example.appreporte.ui.flow.ReporteFlowSession
import com.example.appreporte.ui.flow.UbicacionReporteActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Inicio / Nuevo registro del Módulo C.
 * Permite elegir área y servicio, avisa de JUMAPA y arranca el flujo de captura.
 */
class MainActivity : BaseReporteActivity() {

    private lateinit var repositorio: SiacRepository
    private var areas: List<AreaSiac> = emptyList()
    private var servicios: List<ServicioSiac> = emptyList()
    private var areaSeleccionada: AreaSiac? = null
    private var servicioSeleccionado: ServicioSiac? = null

    private lateinit var actvArea: MaterialAutoCompleteTextView
    private lateinit var actvServicio: MaterialAutoCompleteTextView
    private lateinit var txtPendientes: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        aplicarInsets(findViewById(R.id.root))
        configurarHeader(
            titulo = "Reporte Ciudadano",
            subtitulo = "Celaya, Guanajuato",
            mostrarRegresar = false
        )

        repositorio = SiacRepositoryProvider.obtener(this)

        actvArea = findViewById(R.id.actvArea)
        actvServicio = findViewById(R.id.actvServicio)
        txtPendientes = findViewById(R.id.txtPendientes)
        actvServicio.isEnabled = false

        findViewById<View>(R.id.btnNuevoReporte).setOnClickListener { iniciarReporte() }
        findViewById<View>(R.id.btnJumapa).setOnClickListener { mostrarAvisoJumapa() }

        observarPendientes()
        cargarAreas()
    }

    private fun observarPendientes() {
        lifecycleScope.launch {
            repositorio.reportesPendientesCount.collect { cantidad ->
                txtPendientes.text = if (cantidad == 0) {
                    "Sin reportes pendientes de envío"
                } else {
                    "$cantidad reporte(s) pendiente(s) de envío"
                }
            }
        }
    }

    private fun cargarAreas() {
        lifecycleScope.launch {
            when (val resultado = repositorio.obtenerAreas()) {
                is ResultadoSiac.Exito -> {
                    areas = resultado.datos
                    actvArea.setAdapter(adaptador(areas.map { "${it.claveArea} · ${it.nombreLegible}" }))
                    actvArea.setOnItemClickListener { _, _, posicion, _ ->
                        areas.getOrNull(posicion)?.let { seleccionarArea(it) }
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
        actvArea.setText("${area.claveArea} · ${area.nombreLegible}", false)
        actvServicio.setText("", false)
        actvServicio.isEnabled = false

        lifecycleScope.launch {
            when (val resultado = repositorio.obtenerServiciosPorArea(area.claveArea)) {
                is ResultadoSiac.Exito -> {
                    servicios = resultado.datos
                    actvServicio.isEnabled = servicios.isNotEmpty()
                    actvServicio.setAdapter(adaptador(servicios.map { "${it.claveServicio} · ${it.servicio}" }))
                    actvServicio.setOnItemClickListener { _, _, posicion, _ ->
                        servicios.getOrNull(posicion)?.let { seleccionarServicio(it) }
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
        actvServicio.setText("${servicio.claveServicio} · ${servicio.servicio}", false)
    }

    private fun iniciarReporte() {
        val area = areaSeleccionada
        if (area == null) {
            snack("Selecciona un área municipal.")
            return
        }
        val servicio = servicioSeleccionado
        if (servicio == null) {
            snack("Selecciona el servicio que deseas reportar.")
            return
        }
        if (JumapaDetector.esAreaJumapa(area.nombreLegible)) {
            mostrarAvisoJumapa()
            return
        }

        ReporteFlowSession.nuevo(area, servicio)
        startActivity(Intent(this, UbicacionReporteActivity::class.java))
    }

    private fun mostrarAvisoJumapa() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Este reporte corresponde a JUMAPA")
            .setMessage(
                "Los problemas de agua potable, fugas, medidores y drenaje se atienden " +
                    "en la ventanilla virtual de JUMAPA. No se registrarán como reporte SIAC."
            )
            .setPositiveButton("Ir al portal") { _, _ -> abrirUrl(repositorio.jumapaPortalUrl) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun abrirUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            snack("No se encontró una aplicación para abrir el portal de JUMAPA.")
        }
    }

    private fun adaptador(elementos: List<String>): ArrayAdapter<String> {
        return ArrayAdapter(this, android.R.layout.simple_list_item_1, elementos)
    }
}
