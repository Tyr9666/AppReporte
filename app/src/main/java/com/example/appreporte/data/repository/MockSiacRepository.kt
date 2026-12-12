package com.example.appreporte.data.repository

import com.example.appreporte.data.model.AreaSiac
import com.example.appreporte.data.model.ColoniaSiac
import com.example.appreporte.data.model.DiagnosticoSiac
import com.example.appreporte.data.model.EstadoReporteSiac
import com.example.appreporte.data.model.EstatusReporteSiac
import com.example.appreporte.data.model.PerfilCiudadano
import com.example.appreporte.data.model.ReporteLocal
import com.example.appreporte.data.model.ReporteSiacRequest
import com.example.appreporte.data.model.ResultadoRegistroReporte
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.model.ServicioSiac
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Implementación de SIAC con datos falsos de Celaya.
 *
 * Permite probar todo el flujo (ubicación, captura, clasificación, folio,
 * guardado offline y envío posterior) sin depender del WebService municipal.
 * Cuando [isOnline] devuelve false, los reportes se guardan como pendientes y
 * se pueden reenviar con "Enviar ahora" o de forma automática al recuperar red.
 */
class MockSiacRepository(
    private val isOnline: () -> Boolean = { true },
    private val clock: () -> Long = { System.currentTimeMillis() }
) : SiacRepository {

    private val _reportes = MutableStateFlow<List<ReporteLocal>>(emptyList())
    override val reportesLocales: Flow<List<ReporteLocal>> = _reportes.asStateFlow()

    override val reportesPendientesCount: Flow<Int> =
        _reportes.map { lista -> lista.count { it.pendienteEnvio } }

    private val _perfil = MutableStateFlow<PerfilCiudadano?>(null)
    override val perfilCiudadano: Flow<PerfilCiudadano?> = _perfil.asStateFlow()

    private val _ultimoDiagnostico = MutableStateFlow<DiagnosticoSiac?>(null)
    override val ultimoDiagnostico: StateFlow<DiagnosticoSiac?> = _ultimoDiagnostico.asStateFlow()

    private var siguienteIdLocal = 1L
    private var siguienteFolio = 50_001L

    private val areasMock = listOf(
        AreaSiac("106", "ReportedeAseoPublico", "Aseo Público"),
        AreaSiac("157", "ReportedeBaches", "Baches"),
        AreaSiac("109", "ReportedeAlumbradoPublico", "Alumbrado Público"),
        AreaSiac("130", "TransitoYPoliciaVial", "Tránsito y Policía Vial"),
        AreaSiac("30", "Cultura", "Cultura")
    )

    private val serviciosMock: Map<String, List<ServicioSiac>> = mapOf(
        "106" to listOf(
            servicio("57", "106", "INSPECCION", "LOTE BALDIO O ESCOMBRO", "ASEO PÚBLICO"),
            servicio("58", "106", "RECOLECCION DE BASURA", "BASURA ACUMULADA EN VÍA PÚBLICA", "ASEO PÚBLICO"),
            servicio("59", "106", "LIMPIEZA DE TERRENO", "LIMPIEZA DE PREDIO O BANQUETA", "ASEO PÚBLICO")
        ),
        "157" to listOf(
            servicio("157", "157", "BACHEO DE CALLE", "REPARACIÓN DE BACHE EN CALLE", "OBRAS PÚBLICAS"),
            servicio("158", "157", "REPORTE DE BACHE", "BACHE PROFUNDO O PIEL DE COCODRILO", "OBRAS PÚBLICAS"),
            servicio("159", "157", "REHABILITACION DE PAVIMENTO", "PAVIMENTO DAÑADO", "OBRAS PÚBLICAS")
        ),
        "109" to listOf(
            servicio("109", "109", "LUMINARIA APAGADA", "FOCO O LÁMPARA SIN FUNCIONAR", "ALUMBRADO PÚBLICO"),
            servicio("110", "109", "FOCO FUNDIDO", "CAMBIO DE FOCO EN POSTE", "ALUMBRADO PÚBLICO"),
            servicio("111", "109", "CABLE SUELTO", "CABLEADO ELÉCTRICO EN MAL ESTADO", "ALUMBRADO PÚBLICO")
        ),
        "130" to listOf(
            servicio("130", "130", "ACCIDENTE VIAL", "CHOQUE O ACCIDENTE EN LA VÍA", "TRÁNSITO MUNICIPAL"),
            servicio("131", "130", "SEMAFORO AVERIADO", "SEMÁFORO SIN FUNCIONAR", "TRÁNSITO MUNICIPAL"),
            servicio("132", "130", "VEHICULO MAL ESTACIONADO", "VEHÍCULO OBSTRUYENDO LA VÍA", "TRÁNSITO MUNICIPAL")
        ),
        "30" to listOf(
            servicio("30", "30", "EVENTO CULTURAL", "INFORMACIÓN DE EVENTOS Y TALLERES", "CULTURA"),
            servicio("31", "30", "TALLER MUNICIPAL", "INSCRIPCIÓN A TALLERES", "CULTURA"),
            servicio("32", "30", "APOYO A ARTISTAS", "SOLICITUD DE APOYO CULTURAL", "CULTURA")
        )
    )

    private val coloniasMock = listOf(
        ColoniaSiac("47", "10 DE ABRIL"),
        ColoniaSiac("3", "ALAMEDA"),
        ColoniaSiac("26", "CD. INDUSTRIAL CELAYA"),
        ColoniaSiac("2", "ZONA CENTRO"),
        ColoniaSiac("12", "LAS AMERICAS"),
        ColoniaSiac("18", "RANCHO SECO"),
        ColoniaSiac("21", "SAN JUAN"),
        ColoniaSiac("33", "EL DIEZMO"),
        ColoniaSiac("40", "VALLE HERMOSO"),
        ColoniaSiac("55", "PRESIDENTES"),
        ColoniaSiac("61", "VILLAS DEL BAJIO"),
        ColoniaSiac("70", "SAN ISIDRO")
    )

    override suspend fun obtenerAreas(forzarRecarga: Boolean): ResultadoSiac<List<AreaSiac>> {
        delay(120)
        return exito(areasMock, "Catálogo de áreas (mock)")
    }

    override suspend fun obtenerServiciosPorArea(
        claveArea: String,
        forzarRecarga: Boolean
    ): ResultadoSiac<List<ServicioSiac>> {
        delay(100)
        val servicios = serviciosMock[claveArea.trim()].orEmpty()
        return exito(servicios, "Servicios del área $claveArea (mock)")
    }

    override suspend fun obtenerColonias(forzarRecarga: Boolean): ResultadoSiac<List<ColoniaSiac>> {
        delay(100)
        return exito(coloniasMock, "Catálogo de colonias (mock)")
    }

    override suspend fun buscarColoniaCercana(nombreAproximado: String): ColoniaSiac? {
        return ColoniaMatcher.buscar(coloniasMock, nombreAproximado)
    }

    override suspend fun registrarReporte(
        request: ReporteSiacRequest,
        guardarOfflineSiFalla: Boolean
    ): ResultadoSiac<ResultadoRegistroReporte> {
        delay(180)
        val online = isOnline()
        if (!online && !guardarOfflineSiFalla) {
            return error("Sin conexión a internet. El reporte no se guardó.")
        }

        val ahora = clock()
        val folio = if (online) siguienteFolio++.toString() else null
        val estado = if (online) EstadoReporteSiac.NUEVO else EstadoReporteSiac.PENDIENTE_ENVIO
        val idLocal = siguienteIdLocal++

        val reporte = ReporteLocal(
            idLocal = idLocal,
            folio = folio,
            claveArea = request.claveArea,
            nombreArea = request.nombreArea,
            claveServicio = request.claveServicio,
            nombreServicio = request.nombreServicio.ifBlank {
                serviciosMock[request.claveArea]
                    ?.firstOrNull { it.claveServicio == request.claveServicio }
                    ?.servicio
                    .orEmpty()
            },
            claveColonia = request.claveColonia,
            nombreColonia = request.nombreColonia.ifBlank {
                coloniasMock.firstOrNull { it.claveColonia == request.claveColonia }?.nombre.orEmpty()
            },
            calle = request.calle,
            numero = request.numero,
            entrecalle1 = request.entrecalle1,
            entrecalle2 = request.entrecalle2,
            peticion = request.peticion,
            nombreSolicitante = request.nombreSolicitante,
            domicilioSolicitante = request.domicilioSolicitante,
            telefono = request.telefono,
            mail = request.mail,
            fotoUriLocal = request.fotoUriLocal,
            latitud = request.latitud,
            longitud = request.longitud,
            estado = estado,
            estatusTexto = estado.etiqueta,
            observaciones = "",
            fechaCaptura = if (online) formatoFecha(ahora) else "",
            fechaModificacion = formatoFecha(ahora),
            pendienteEnvio = !online,
            ultimoHttpCode = if (online) 200 else null,
            ultimoDetalleDiagnostico = if (online) {
                "Folio asignado correctamente."
            } else {
                "Reporte guardado localmente; pendiente de envío."
            },
            creadoEnMillis = ahora,
            actualizadoEnMillis = ahora
        )
        _reportes.value = _reportes.value + reporte

        val diagnostico = DiagnosticoSiac(
            operacion = "RegistraReporteSIAC(mock)",
            httpCode = if (online) 200 else null,
            exitoso = online,
            detalle = if (online) {
                "Reporte registrado en modo mock con folio $folio"
            } else {
                "Reporte guardado localmente; se enviará al recuperar internet"
            }
        )
        _ultimoDiagnostico.value = diagnostico

        return ResultadoSiac.Exito(
            datos = ResultadoRegistroReporte(
                idLocal = idLocal,
                folio = folio,
                enviadoEnLinea = online,
                diagnostico = diagnostico
            ),
            desdeCache = false,
            diagnostico = diagnostico
        )
    }

    override suspend fun guardarReporteSinEnvio(request: ReporteSiacRequest): ResultadoSiac<Long> {
        delay(120)
        val ahora = clock()
        val idLocal = siguienteIdLocal++
        val estado = EstadoReporteSiac.PENDIENTE_ENRUTAR
        val reporte = ReporteLocal(
            idLocal = idLocal,
            folio = null,
            claveArea = request.claveArea,
            nombreArea = request.nombreArea,
            claveServicio = request.claveServicio,
            nombreServicio = request.nombreServicio,
            claveColonia = request.claveColonia,
            nombreColonia = request.nombreColonia.ifBlank {
                coloniasMock.firstOrNull { it.claveColonia == request.claveColonia }?.nombre.orEmpty()
            },
            calle = request.calle,
            numero = request.numero,
            entrecalle1 = request.entrecalle1,
            entrecalle2 = request.entrecalle2,
            peticion = request.peticion,
            nombreSolicitante = request.nombreSolicitante,
            domicilioSolicitante = request.domicilioSolicitante,
            telefono = request.telefono,
            mail = request.mail,
            fotoUriLocal = request.fotoUriLocal,
            latitud = request.latitud,
            longitud = request.longitud,
            estado = estado,
            estatusTexto = estado.etiqueta,
            observaciones = "",
            fechaCaptura = "",
            fechaModificacion = formatoFecha(ahora),
            pendienteEnvio = false,
            ultimoHttpCode = null,
            ultimoDetalleDiagnostico = estado.etiqueta,
            creadoEnMillis = ahora,
            actualizadoEnMillis = ahora
        )
        _reportes.value = _reportes.value + reporte
        return exito(idLocal, estado.etiqueta)
    }

    override suspend fun enviarReportePendiente(idLocal: Long): ResultadoSiac<ResultadoRegistroReporte> {
        delay(150)
        val actual = _reportes.value.firstOrNull { it.idLocal == idLocal }
            ?: return error("No se encontró el reporte local #$idLocal.")

        if (!actual.pendienteEnvio && !actual.folio.isNullOrBlank()) {
            val diagnostico = DiagnosticoSiac(
                operacion = "RegistraReporteSIAC(mock)",
                httpCode = actual.ultimoHttpCode,
                exitoso = true,
                detalle = "El reporte ya tenía folio ${actual.folio}"
            )
            _ultimoDiagnostico.value = diagnostico
            return ResultadoSiac.Exito(
                ResultadoRegistroReporte(idLocal, actual.folio, true, diagnostico),
                diagnostico = diagnostico
            )
        }

        if (!isOnline()) {
            return error("Aún no hay conexión a internet. El reporte sigue pendiente.")
        }

        val folio = siguienteFolio++.toString()
        val ahora = clock()
        val actualizado = actual.copy(
            folio = folio,
            estado = EstadoReporteSiac.NUEVO,
            estatusTexto = EstadoReporteSiac.NUEVO.etiqueta,
            pendienteEnvio = false,
            fechaCaptura = formatoFecha(ahora),
            ultimoHttpCode = 200,
            ultimoDetalleDiagnostico = "Reporte enviado correctamente.",
            actualizadoEnMillis = ahora
        )
        _reportes.value = _reportes.value.map { if (it.idLocal == idLocal) actualizado else it }

        val diagnostico = DiagnosticoSiac(
            operacion = "RegistraReporteSIAC(mock)",
            httpCode = 200,
            exitoso = true,
            detalle = "Reporte pendiente enviado en modo mock con folio $folio"
        )
        _ultimoDiagnostico.value = diagnostico
        return ResultadoSiac.Exito(
            ResultadoRegistroReporte(idLocal, folio, true, diagnostico),
            diagnostico = diagnostico
        )
    }

    override suspend fun sincronizarPendientes(): ResultadoSiac<Int> {
        val pendientes = _reportes.value.filter { it.pendienteEnvio }
        if (pendientes.isEmpty()) return exito(0, "Sin reportes pendientes (mock)")
        if (!isOnline()) return error("Sin conexión: los reportes siguen pendientes.")

        var enviados = 0
        pendientes.forEach { pendiente ->
            val folio = siguienteFolio++.toString()
            val ahora = clock()
            val actualizado = pendiente.copy(
                folio = folio,
                estado = EstadoReporteSiac.NUEVO,
                estatusTexto = EstadoReporteSiac.NUEVO.etiqueta,
                pendienteEnvio = false,
                fechaCaptura = formatoFecha(ahora),
                ultimoHttpCode = 200,
                ultimoDetalleDiagnostico = "Reporte sincronizado automáticamente.",
                actualizadoEnMillis = ahora
            )
            _reportes.value = _reportes.value.map {
                if (it.idLocal == pendiente.idLocal) actualizado else it
            }
            enviados++
        }
        return exito(enviados, "Se enviaron $enviados reporte(s) pendiente(s) (mock)")
    }

    override suspend fun consultarEstatusPorFolio(
        folio: String,
        guardarEnHistorial: Boolean
    ): ResultadoSiac<EstatusReporteSiac> {
        delay(120)
        val limpio = folio.trim()
        if (limpio.isEmpty()) return error("Ingresa un folio SIAC válido.")

        val local = _reportes.value.firstOrNull { it.folio == limpio }
        val estado = local?.estado ?: EstadoReporteSiac.NUEVO
        val estatus = EstatusReporteSiac(
            folio = limpio,
            estado = estado,
            estatusTexto = estado.etiqueta,
            observaciones = local?.observaciones.orEmpty(),
            fechaCaptura = local?.fechaCaptura?.ifBlank { formatoFecha(clock()) }
                ?: formatoFecha(clock()),
            fechaModificacion = local?.fechaModificacion?.ifBlank { formatoFecha(clock()) }
                ?: formatoFecha(clock())
        )
        return exito(estatus, "Consulta de estatus (mock)")
    }

    override suspend fun refrescarEstatusLocales(): ResultadoSiac<Int> {
        val conFolio = _reportes.value.count { !it.folio.isNullOrBlank() }
        return exito(conFolio, "Estatus locales refrescados (mock)")
    }

    override suspend fun obtenerReporteLocal(idLocal: Long): ReporteLocal? {
        return _reportes.value.firstOrNull { it.idLocal == idLocal }
    }

    override suspend fun guardarPerfilCiudadano(perfil: PerfilCiudadano) {
        _perfil.value = perfil
    }

    override suspend fun obtenerPerfilCiudadano(): PerfilCiudadano? = _perfil.value

    override suspend fun cerrarSesionCiudadano() {
        _perfil.value = null
    }

    override fun esIncidenciaJumapa(descripcion: String): Boolean =
        JumapaDetector.esIncidencia(descripcion)

    private fun servicio(
        clave: String,
        claveArea: String,
        nombre: String,
        descripcion: String,
        departamento: String
    ) = ServicioSiac(
        claveServicio = clave,
        claveArea = claveArea,
        servicio = nombre,
        descripcion = descripcion,
        tiempoRespuesta = "48 hrs",
        direccion = "DIRECCIÓN GENERAL",
        departamento = departamento
    )

    private fun <T> exito(datos: T, detalle: String): ResultadoSiac.Exito<T> {
        val diagnostico = DiagnosticoSiac(
            operacion = "Mock SIAC",
            httpCode = 200,
            exitoso = true,
            detalle = detalle
        )
        _ultimoDiagnostico.value = diagnostico
        return ResultadoSiac.Exito(datos, desdeCache = false, diagnostico = diagnostico)
    }

    private fun error(mensaje: String): ResultadoSiac.Error {
        val diagnostico = DiagnosticoSiac(
            operacion = "Mock SIAC",
            httpCode = null,
            exitoso = false,
            detalle = mensaje
        )
        _ultimoDiagnostico.value = diagnostico
        return ResultadoSiac.Error(mensaje, diagnostico = diagnostico)
    }

    private fun formatoFecha(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date(millis))
}
