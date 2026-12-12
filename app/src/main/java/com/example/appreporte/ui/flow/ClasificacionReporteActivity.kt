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
import com.example.appreporte.data.model.Clasificacion
import com.example.appreporte.data.model.DiagnosticoSiac
import com.example.appreporte.data.model.ReporteSiacRequest
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.model.ServicioSiac
import com.example.appreporte.data.remote.ClasificadorApi
import com.example.appreporte.data.repository.JumapaDetector
import com.example.appreporte.data.repository.SiacRepository
import com.example.appreporte.data.repository.SiacRepositoryProvider
import com.example.appreporte.data.util.ImagenUtil
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Paso 4 del flujo: clasifica automáticamente con IA o permite selección
 * manual, y registra/enruta el reporte según el destino.
 */
class ClasificacionReporteActivity : BaseReporteActivity() {

    private enum class DestinoModo {
        SIAC,
        PENDIENTE,
        JUMAPA
    }

    private lateinit var repositorio: SiacRepository
    private lateinit var txtClasificacionIA: TextView
    private lateinit var btnCambiarCategoria: MaterialButton
    private lateinit var llSelectoresManual: LinearLayout
    private lateinit var actvArea: MaterialAutoCompleteTextView
    private lateinit var actvServicio: MaterialAutoCompleteTextView
    private lateinit var cardAvisoJumapa: View
    private lateinit var btnConfirmar: MaterialButton
    private lateinit var txtPieEnvio: TextView
    private lateinit var llFotos: LinearLayout

    private var areas: List<AreaSiac> = emptyList()
    private var servicios: List<ServicioSiac> = emptyList()
    private var areaSeleccionada: AreaSiac? = null
    private var servicioSeleccionado: ServicioSiac? = null
    private var modoDestino: DestinoModo = DestinoModo.SIAC
    private var clasificacionActual: Clasificacion? = null
    private var avisoRespaldoMostrado = false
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

        txtClasificacionIA = findViewById(R.id.txtClasificacionIA)
        btnCambiarCategoria = findViewById(R.id.btnCambiarCategoria)
        llSelectoresManual = findViewById(R.id.llSelectoresManual)
        actvArea = findViewById(R.id.actvAreaClasif)
        actvServicio = findViewById(R.id.actvServicioClasif)
        cardAvisoJumapa = findViewById(R.id.cardAvisoJumapa)
        btnConfirmar = findViewById(R.id.btnConfirmarEnvio)
        txtPieEnvio = findViewById(R.id.txtPieEnvio)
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

        btnCambiarCategoria.setOnClickListener { mostrarSelectoresManuales() }
        btnConfirmar.setOnClickListener { alConfirmar() }
        findViewById<View>(R.id.btnRegresarCaptura).setOnClickListener { finish() }

        iniciarClasificacion()
    }

    private fun renderFotos() {
        FotosRenderer.render(llFotos, borrador.fotos)
    }

    private fun iniciarClasificacion() {
        txtClasificacionIA.text = "Analizando tu reporte…"
        btnConfirmar.isEnabled = false
        btnCambiarCategoria.visibility = View.GONE
        llSelectoresManual.visibility = View.GONE
        cardAvisoJumapa.visibility = View.GONE

        val rutaPrimeraFoto = borrador.fotos.firstOrNull()
        val huellaActual = "${borrador.peticion.trim()}|${rutaPrimeraFoto.orEmpty()}"

        lifecycleScope.launch {
            val areasDeferred = async { repositorio.obtenerAreas() }

            val resultadoIA = if (borrador.huella == huellaActual && borrador.clasificacion != null) {
                ResultadoSiac.Exito(borrador.clasificacion!!)
            } else {
                val fotoPreparada = prepararPrimeraFoto(rutaPrimeraFoto)
                ClasificadorApi.clasificar(borrador.peticion, fotoPreparada)
            }

            var errorAreasMensaje: String? = null
            when (val resAreas = areasDeferred.await()) {
                is ResultadoSiac.Exito -> {
                    areas = resAreas.datos
                    poblarAdapterAreas()
                    mostrarAvisoRespaldoSiAplica(resAreas.desdeCache, resAreas.diagnostico)
                }
                is ResultadoSiac.Error -> {
                    areas = emptyList()
                    errorAreasMensaje = resAreas.mensaje
                }
            }

            when (resultadoIA) {
                is ResultadoSiac.Exito -> {
                    val clasificacion = resultadoIA.datos
                    borrador.clasificacion = clasificacion
                    borrador.huella = huellaActual
                    clasificacionActual = clasificacion
                    aplicarResultadoIA(clasificacion)
                }
                is ResultadoSiac.Error -> {
                    borrador.clasificacion = null
                    borrador.huella = null
                    clasificacionActual = null
                    mostrarErrorOManual(resultadoIA.mensaje)
                }
            }

            if (errorAreasMensaje != null && resultadoIA is ResultadoSiac.Exito) {
                snack("No se pudo cargar el catálogo de áreas: $errorAreasMensaje")
            }
        }
    }

    private suspend fun prepararPrimeraFoto(ruta: String?): File? = withContext(Dispatchers.IO) {
        if (ruta.isNullOrBlank()) return@withContext null
        val origen = File(ruta)
        if (!origen.exists() || origen.length() <= 0L) return@withContext null
        try {
            ImagenUtil.prepararJpeg(origen, cacheDir)
        } catch (_: Exception) {
            null
        }
    }

    private fun poblarAdapterAreas() {
        actvArea.setAdapter(
            ArrayAdapter(
                this,
                android.R.layout.simple_list_item_1,
                areas.map { "${it.claveArea} · ${it.nombreLegible}" }
            )
        )
    }

    private suspend fun aplicarResultadoIA(c: Clasificacion) {
        when (c.destino.trim().lowercase()) {
            "siac" -> {
                val claveAreaStr = c.claveArea?.toString()
                val claveServicioStr = c.claveServicio?.toString()
                val area = claveAreaStr?.let { clave -> areas.firstOrNull { it.claveArea == clave } }
                if (area == null || claveServicioStr == null) {
                    mostrarRevisionManual()
                    return
                }

                when (val resServicios = repositorio.obtenerServiciosPorArea(area.claveArea)) {
                    is ResultadoSiac.Exito -> {
                        mostrarAvisoRespaldoSiAplica(resServicios.desdeCache, resServicios.diagnostico)
                        servicios = resServicios.datos
                        poblarAdapterServicios()
                        val servicio = servicios.firstOrNull { it.claveServicio == claveServicioStr }
                        if (servicio == null) {
                            preseleccionarAreaEnDropdown(area)
                            mostrarRevisionManual()
                            return
                        }

                        areaSeleccionada = area
                        servicioSeleccionado = servicio
                        borrador.area = area
                        borrador.servicio = servicio
                        preseleccionarAreaEnDropdown(area)
                        seleccionarServicio(servicio)

                        modoDestino = DestinoModo.SIAC
                        txtClasificacionIA.text = "${servicio.servicio} · ${area.nombreLegible}"
                        llSelectoresManual.visibility = View.GONE
                        btnCambiarCategoria.visibility = View.VISIBLE
                        cardAvisoJumapa.visibility = View.GONE
                        btnConfirmar.text = "Confirmar y enviar"
                        btnConfirmar.isEnabled = !enviando
                        txtPieEnvio.text = "Se enviará a la dependencia correspondiente"

                        if (intent.getBooleanExtra(EXTRA_ENVIAR_DIRECTO, false)) {
                            snack("Revisa la clasificación y confirma el envío.")
                        }
                    }
                    is ResultadoSiac.Error -> {
                        mostrarRevisionManual()
                    }
                }
            }

            "pendiente" -> {
                modoDestino = DestinoModo.PENDIENTE
                val resumen = c.resumen.ifBlank { "Reporte clasificado" }
                txtClasificacionIA.text =
                    "$resumen\nNo hay un servicio en línea para este tipo de reporte; lo guardaremos y lo turnaremos"
                llSelectoresManual.visibility = View.GONE
                btnCambiarCategoria.visibility = View.VISIBLE
                cardAvisoJumapa.visibility = View.GONE
                btnConfirmar.text = "Guardar reporte"
                btnConfirmar.isEnabled = !enviando
                txtPieEnvio.text = "Se guardará y se turnará"
            }

            "jumapa" -> {
                modoDestino = DestinoModo.JUMAPA
                txtClasificacionIA.text = c.resumen.ifBlank { "Reporte correspondiente a JUMAPA" }
                llSelectoresManual.visibility = View.GONE
                btnCambiarCategoria.visibility = View.VISIBLE
                cardAvisoJumapa.visibility = View.VISIBLE
                btnConfirmar.text = "Ir al portal de JUMAPA"
                btnConfirmar.isEnabled = true
                txtPieEnvio.text = "Se atiende en el portal de JUMAPA"
            }

            else -> {
                mostrarRevisionManual()
            }
        }
    }

    private fun mostrarRevisionManual() {
        modoDestino = DestinoModo.SIAC
        txtClasificacionIA.text = "No pudimos identificarlo con certeza"
        llSelectoresManual.visibility = View.VISIBLE
        btnCambiarCategoria.visibility = View.GONE
        preseleccionarDesdeBorrador()
        actualizarEstadoManual()
    }

    private fun mostrarErrorOManual(mensajeUsuario: String) {
        mostrarRevisionManual()
        snack(mensajeUsuario)
    }

    private fun mostrarSelectoresManuales() {
        modoDestino = DestinoModo.SIAC
        llSelectoresManual.visibility = View.VISIBLE
        btnCambiarCategoria.visibility = View.GONE

        val actualArea = areaSeleccionada
            ?: borrador.area
            ?: clasificacionActual?.claveArea?.toString()?.let { clave ->
                areas.firstOrNull { it.claveArea == clave }
            }
        if (actualArea != null) {
            preseleccionarAreaEnDropdown(actualArea)
            if (servicios.isEmpty() || servicios.firstOrNull()?.claveArea != actualArea.claveArea) {
                cargarServicios(actualArea.claveArea, preseleccionar = true)
            } else {
                servicioSeleccionado?.let { seleccionarServicio(it) }
            }
        }
        actualizarEstadoManual()
    }

    private fun preseleccionarDesdeBorrador() {
        val actual = areaSeleccionada ?: borrador.area ?: return
        val encontrada = areas.firstOrNull { it.claveArea == actual.claveArea } ?: return
        preseleccionarAreaEnDropdown(encontrada)
        cargarServicios(encontrada.claveArea, preseleccionar = true)
    }

    private fun preseleccionarAreaEnDropdown(area: AreaSiac) {
        areaSeleccionada = area
        borrador.area = area
        actvArea.setText("${area.claveArea} · ${area.nombreLegible}", false)
    }

    private fun poblarAdapterServicios() {
        actvServicio.isEnabled = servicios.isNotEmpty()
        actvServicio.setAdapter(
            ArrayAdapter(
                this,
                android.R.layout.simple_list_item_1,
                servicios.map { "${it.claveServicio} · ${it.servicio}" }
            )
        )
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

        actualizarEstadoManual()
        cargarServicios(area.claveArea, preseleccionar = false)
    }

    private fun cargarServicios(claveArea: String, preseleccionar: Boolean) {
        lifecycleScope.launch {
            when (val resultado = repositorio.obtenerServiciosPorArea(claveArea)) {
                is ResultadoSiac.Exito -> {
                    mostrarAvisoRespaldoSiAplica(resultado.desdeCache, resultado.diagnostico)
                    servicios = resultado.datos
                    poblarAdapterServicios()

                    if (preseleccionar) {
                        val claveObjetivo = servicioSeleccionado?.claveServicio
                            ?: borrador.servicio?.claveServicio
                            ?: clasificacionActual?.claveServicio?.toString()
                        val indice = servicios.indexOfFirst { it.claveServicio == claveObjetivo }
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

    private fun mostrarAvisoRespaldoSiAplica(desdeCache: Boolean, diagnostico: DiagnosticoSiac?) {
        if (desdeCache && diagnostico?.exitoso == false && !avisoRespaldoMostrado) {
            avisoRespaldoMostrado = true
            snack("Sin conexión con el municipio: usando catálogo guardado")
        }
    }

    private fun esJumapaLocal(): Boolean {
        val area = areaSeleccionada
        return (area != null && JumapaDetector.esAreaJumapa(area.nombreLegible)) ||
            repositorio.esIncidenciaJumapa(borrador.peticion)
    }

    private fun actualizarEstadoManual() {
        val jumapa = esJumapaLocal()
        if (jumapa) {
            modoDestino = DestinoModo.JUMAPA
            cardAvisoJumapa.visibility = View.VISIBLE
            btnConfirmar.text = "Ir al portal de JUMAPA"
            btnConfirmar.isEnabled = true
            txtPieEnvio.text = "Se atiende en el portal de JUMAPA"
        } else {
            modoDestino = DestinoModo.SIAC
            cardAvisoJumapa.visibility = View.GONE
            btnConfirmar.text = "Confirmar y enviar"
            btnConfirmar.isEnabled = !enviando
            txtPieEnvio.text = "Se enviará a la dependencia correspondiente"
        }
    }

    private fun alConfirmar() {
        if (enviando) return

        when (modoDestino) {
            DestinoModo.JUMAPA -> abrirJumapa()
            DestinoModo.PENDIENTE -> guardarPendienteEnrutar()
            DestinoModo.SIAC -> {
                if (esJumapaLocal()) {
                    actualizarEstadoManual()
                    abrirJumapa()
                } else {
                    confirmarEnvioSiac()
                }
            }
        }
    }

    private fun validarUbicacionYDescripcion(): Boolean {
        if (borrador.colonia == null) {
            snack("Falta la colonia del reporte. Regresa a ubicación.")
            return false
        }
        if (borrador.calle.isBlank()) {
            snack("Falta la calle del reporte. Regresa a ubicación.")
            return false
        }
        if (borrador.peticion.isBlank()) {
            snack("Falta la descripción del reporte. Regresa a captura.")
            return false
        }
        return true
    }

    private fun construirRequest(
        claveArea: String,
        nombreArea: String,
        claveServicio: String,
        nombreServicio: String
    ): ReporteSiacRequest {
        val colonia = borrador.colonia!!
        return ReporteSiacRequest(
            claveServicio = claveServicio,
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
            claveArea = claveArea,
            nombreArea = nombreArea,
            nombreServicio = nombreServicio,
            nombreColonia = colonia.nombre,
            fotoUriLocal = FotoReporteHelper.serializar(borrador.fotos),
            latitud = borrador.latitud,
            longitud = borrador.longitud
        )
    }

    private fun guardarPendienteEnrutar() {
        if (!validarUbicacionYDescripcion()) return
        val clasif = clasificacionActual
        val request = construirRequest(
            claveArea = clasif?.claveArea?.toString().orEmpty(),
            nombreArea = "Pendiente de enrutar",
            claveServicio = "",
            nombreServicio = clasif?.resumen?.ifBlank { "Turnado a dependencia" } ?: "Turnado a dependencia"
        )

        enviando = true
        btnConfirmar.isEnabled = false
        btnConfirmar.text = "Guardando…"

        lifecycleScope.launch {
            when (val resultado = repositorio.guardarReporteSinEnvio(request)) {
                is ResultadoSiac.Exito -> {
                    startActivity(
                        Intent(
                            this@ClasificacionReporteActivity,
                            FolioReporteActivity::class.java
                        )
                            .putExtra(FolioReporteActivity.EXTRA_ID_LOCAL, resultado.datos)
                            .putExtra(FolioReporteActivity.EXTRA_PENDIENTE_ENRUTAR, true)
                    )
                    finish()
                }
                is ResultadoSiac.Error -> {
                    enviando = false
                    btnConfirmar.isEnabled = true
                    btnConfirmar.text = "Guardar reporte"
                    snack("No se pudo guardar el reporte: ${resultado.mensaje}")
                }
            }
        }
    }

    private fun confirmarEnvioSiac() {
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
        if (!validarUbicacionYDescripcion()) return

        val request = construirRequest(
            claveArea = area.claveArea,
            nombreArea = area.nombreLegible,
            claveServicio = servicio.claveServicio,
            nombreServicio = servicio.servicio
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
