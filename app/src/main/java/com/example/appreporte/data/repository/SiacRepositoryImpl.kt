package com.example.appreporte.data.repository

import android.content.Context
import android.util.Log
import com.example.appreporte.data.local.AppReporteDatabase
import com.example.appreporte.data.local.AreaEntity
import com.example.appreporte.data.local.CatalogoRespaldo
import com.example.appreporte.data.local.CiudadanoEntity
import com.example.appreporte.data.local.ColoniaEntity
import com.example.appreporte.data.local.ReporteLocalEntity
import com.example.appreporte.data.local.ServicioEntity
import com.example.appreporte.data.local.SiacDao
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
import com.example.appreporte.data.remote.SiacCallResult
import com.example.appreporte.data.remote.SiacHttpException
import com.example.appreporte.data.remote.SiacSoapClient
import com.example.appreporte.data.remote.SiacSoapConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.text.Normalizer

class SiacRepositoryImpl(
    private val dao: SiacDao,
    private val soapClient: SiacSoapClient = SiacSoapClient(),
    private val cacheTtlMillis: Long = SiacSoapConfig.CACHE_TTL_MILLIS,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val catalogoRespaldo: CatalogoRespaldo? = null
) : SiacRepository {

    private val _ultimoDiagnostico = MutableStateFlow<DiagnosticoSiac?>(null)
    override val ultimoDiagnostico: StateFlow<DiagnosticoSiac?> = _ultimoDiagnostico.asStateFlow()

    override val reportesLocales: Flow<List<ReporteLocal>> =
        dao.observeReportesLocales().map { list -> list.map { it.toDomain() } }

    override val reportesPendientesCount: Flow<Int> = dao.observePendientesCount()

    override val perfilCiudadano: Flow<PerfilCiudadano?> =
        dao.observePerfilCiudadano().map { it?.toDomain() }

    override suspend fun obtenerAreas(forzarRecarga: Boolean): ResultadoSiac<List<AreaSiac>> {
        return obtenerCatalogoConRespaldo(
            operacion = "ConsultaCatalogosSIAC(catalogoAreas)",
            forzarRecarga = forzarRecarga,
            leerCache = { dao.getAreas().map { it.toDomain() } },
            leerTimestamp = { dao.getCatalogoTimestamp("areas") },
            consultarRed = { soapClient.fetchAreas() },
            guardarCache = { datos, ahora -> dao.replaceAreas(datos.map { it.toEntity() }, ahora) },
            leerRespaldo = { catalogoRespaldo?.areas().orEmpty() }
        )
    }

    override suspend fun obtenerServiciosPorArea(
        claveArea: String,
        forzarRecarga: Boolean
    ): ResultadoSiac<List<ServicioSiac>> {
        val areaKey = claveArea.trim()
        if (areaKey.isEmpty()) {
            return ResultadoSiac.Error("La claveArea es obligatoria para consultar servicios.")
        }
        return obtenerCatalogoConRespaldo(
            operacion = "ConsultaCatalogosSIAC(catalogoServiciosxArea:$areaKey)",
            forzarRecarga = forzarRecarga,
            leerCache = { dao.getServiciosPorArea(areaKey).map { it.toDomain() } },
            leerTimestamp = { dao.getCatalogoTimestamp("servicios_$areaKey") },
            consultarRed = { soapClient.fetchServiciosPorArea(areaKey) },
            guardarCache = { datos, ahora ->
                dao.replaceServiciosPorArea(areaKey, datos.map { it.toEntity() }, ahora)
            },
            leerRespaldo = { catalogoRespaldo?.serviciosPorArea(areaKey).orEmpty() }
        )
    }

    override suspend fun obtenerColonias(forzarRecarga: Boolean): ResultadoSiac<List<ColoniaSiac>> {
        return obtenerCatalogoConRespaldo(
            operacion = "ConsultaCatalogosSIAC(catalogoColonias)",
            forzarRecarga = forzarRecarga,
            leerCache = { dao.getColonias().map { it.toDomain() } },
            leerTimestamp = { dao.getCatalogoTimestamp("colonias") },
            consultarRed = { soapClient.fetchColonias() },
            guardarCache = { datos, ahora -> dao.replaceColonias(datos.map { it.toEntity() }, ahora) },
            leerRespaldo = { catalogoRespaldo?.colonias().orEmpty() }
        )
    }

    private suspend fun <T> obtenerCatalogoConRespaldo(
        operacion: String,
        forzarRecarga: Boolean,
        leerCache: suspend () -> List<T>,
        leerTimestamp: suspend () -> Long?,
        consultarRed: suspend () -> SiacCallResult<List<T>>,
        guardarCache: suspend (List<T>, Long) -> Unit,
        leerRespaldo: suspend () -> List<T>
    ): ResultadoSiac<List<T>> {
        val cached = leerCache()
        val lastUpdated = leerTimestamp()
        if (!forzarRecarga && cached.isNotEmpty() && isCacheValid(lastUpdated)) {
            return ResultadoSiac.Exito(cached, desdeCache = true, diagnostico = null)
        }

        return try {
            val remote = consultarRed()
            _ultimoDiagnostico.value = remote.diagnostico
            guardarCache(remote.data, clock())
            ResultadoSiac.Exito(remote.data, desdeCache = false, diagnostico = remote.diagnostico)
        } catch (e: Exception) {
            val diag = extractDiagnostico(operacion, e)
            _ultimoDiagnostico.value = diag
            if (cached.isNotEmpty()) {
                logWarn("usando respaldo: caché de Room vencida (${diag.detalle})")
                ResultadoSiac.Exito(cached, desdeCache = true, diagnostico = diag)
            } else {
                val respaldo = leerRespaldo()
                if (respaldo.isNotEmpty()) {
                    logWarn("usando respaldo: assets/siac_respaldo (${diag.detalle})")
                    ResultadoSiac.Exito(respaldo, desdeCache = true, diagnostico = diag)
                } else {
                    ResultadoSiac.Error(diag.detalle, diagnostico = diag, causa = e)
                }
            }
        }
    }

    private fun logWarn(mensaje: String) {
        try {
            Log.w("SIAC", mensaje)
        } catch (_: RuntimeException) {
            // Ignorado en pruebas unitarias JVM sin android.util.Log mockeado.
        }
    }

    override suspend fun buscarColoniaCercana(nombreAproximado: String): ColoniaSiac? {
        val queryNorm = normalizeText(nombreAproximado)
            .removePrefix("colonia ")
            .removePrefix("col ")
            .removePrefix("fraccionamiento ")
            .removePrefix("fracc ")
            .trim()
        if (queryNorm.isEmpty()) return null

        val colonias = when (val res = obtenerColonias()) {
            is ResultadoSiac.Exito -> res.datos
            is ResultadoSiac.Error -> return null
        }

        // 1. Coincidencia exacta normalizada
        colonias.firstOrNull { normalizeText(it.nombre) == queryNorm }?.let { return it }

        // 2. Coincidencia por contención
        colonias.firstOrNull {
            val colNorm = normalizeText(it.nombre)
            colNorm.contains(queryNorm) || queryNorm.contains(colNorm)
        }?.let { return it }

        // 3. Mayor coincidencia de tokens significativos
        val queryTokens = queryNorm.split(" ").filter { it.length >= 3 }.toSet()
        if (queryTokens.isEmpty()) return null
        return colonias
            .map { colonia ->
                val colTokens = normalizeText(colonia.nombre).split(" ").filter { it.length >= 3 }.toSet()
                colonia to queryTokens.intersect(colTokens).size
            }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
    }

    override suspend fun registrarReporte(
        request: ReporteSiacRequest,
        guardarOfflineSiFalla: Boolean
    ): ResultadoSiac<ResultadoRegistroReporte> {
        val now = clock()
        return try {
            val remote = soapClient.registrarReporte(request)
            _ultimoDiagnostico.value = remote.diagnostico
            val folio = remote.data
            val entity = request.toEntity(
                folio = folio,
                estado = EstadoReporteSiac.NUEVO,
                estatusTexto = EstadoReporteSiac.NUEVO.etiqueta,
                pendienteEnvio = false,
                diagnostico = remote.diagnostico,
                nowMillis = now
            )
            val idLocal = dao.insertReporte(entity)
            ResultadoSiac.Exito(
                datos = ResultadoRegistroReporte(
                    idLocal = idLocal,
                    folio = folio,
                    enviadoEnLinea = true,
                    diagnostico = remote.diagnostico
                ),
                desdeCache = false,
                diagnostico = remote.diagnostico
            )
        } catch (e: Exception) {
            val diag = extractDiagnostico("RegistraReporteSIAC", e)
            _ultimoDiagnostico.value = diag
            if (guardarOfflineSiFalla) {
                val entity = request.toEntity(
                    folio = null,
                    estado = EstadoReporteSiac.PENDIENTE_ENVIO,
                    estatusTexto = EstadoReporteSiac.PENDIENTE_ENVIO.etiqueta,
                    pendienteEnvio = true,
                    diagnostico = diag,
                    nowMillis = now
                )
                val idLocal = dao.insertReporte(entity)
                ResultadoSiac.Exito(
                    datos = ResultadoRegistroReporte(
                        idLocal = idLocal,
                        folio = null,
                        enviadoEnLinea = false,
                        diagnostico = diag
                    ),
                    desdeCache = false,
                    diagnostico = diag
                )
            } else {
                ResultadoSiac.Error(diag.detalle, diagnostico = diag, causa = e)
            }
        }
    }

    override suspend fun guardarReporteSinEnvio(request: ReporteSiacRequest): ResultadoSiac<Long> {
        val now = clock()
        return try {
            val diag = DiagnosticoSiac(
                operacion = "GuardarReporteSinEnvio",
                httpCode = null,
                exitoso = true,
                detalle = EstadoReporteSiac.PENDIENTE_ENRUTAR.etiqueta,
                timestampMillis = now
            )
            val entity = request.toEntity(
                folio = null,
                estado = EstadoReporteSiac.PENDIENTE_ENRUTAR,
                estatusTexto = EstadoReporteSiac.PENDIENTE_ENRUTAR.etiqueta,
                pendienteEnvio = false,
                diagnostico = diag,
                nowMillis = now
            )
            val idLocal = dao.insertReporte(entity)
            ResultadoSiac.Exito(idLocal, desdeCache = false, diagnostico = diag)
        } catch (e: Exception) {
            ResultadoSiac.Error(
                mensaje = e.message ?: "No se pudo guardar el reporte en el dispositivo.",
                causa = e
            )
        }
    }

    override suspend fun enviarReportePendiente(idLocal: Long): ResultadoSiac<ResultadoRegistroReporte> {
        val local = dao.getReporteById(idLocal)
            ?: return ResultadoSiac.Error("No se encontró el reporte local #$idLocal.")
        if (local.estadoCodigo == EstadoReporteSiac.PENDIENTE_ENRUTAR.codigo) {
            return ResultadoSiac.Error("Este reporte quedó pendiente de enrutar y no se envía al SIAC.")
        }
        if (!local.pendienteEnvio && !local.folio.isNullOrBlank()) {
            val diag = DiagnosticoSiac(
                operacion = "RegistraReporteSIAC",
                httpCode = local.ultimoHttpCode,
                exitoso = true,
                detalle = "El reporte ya tenía folio ${local.folio}"
            )
            return ResultadoSiac.Exito(
                ResultadoRegistroReporte(idLocal, local.folio, enviadoEnLinea = true, diagnostico = diag),
                diagnostico = diag
            )
        }

        val req = local.toRequest()
        return try {
            val remote = soapClient.registrarReporte(req)
            _ultimoDiagnostico.value = remote.diagnostico
            val folio = remote.data
            val now = clock()
            dao.updateReporte(
                local.copy(
                    folio = folio,
                    estadoCodigo = EstadoReporteSiac.NUEVO.codigo,
                    estatusTexto = EstadoReporteSiac.NUEVO.etiqueta,
                    pendienteEnvio = false,
                    ultimoHttpCode = remote.diagnostico.httpCode,
                    ultimoDetalleDiagnostico = remote.diagnostico.detalle,
                    actualizadoEnMillis = now
                )
            )
            ResultadoSiac.Exito(
                ResultadoRegistroReporte(
                    idLocal = idLocal,
                    folio = folio,
                    enviadoEnLinea = true,
                    diagnostico = remote.diagnostico
                ),
                diagnostico = remote.diagnostico
            )
        } catch (e: Exception) {
            val diag = extractDiagnostico("RegistraReporteSIAC", e)
            _ultimoDiagnostico.value = diag
            dao.updateReporte(
                local.copy(
                    ultimoHttpCode = diag.httpCode,
                    ultimoDetalleDiagnostico = diag.detalle,
                    actualizadoEnMillis = clock()
                )
            )
            ResultadoSiac.Error(diag.detalle, diagnostico = diag, causa = e)
        }
    }

    override suspend fun sincronizarPendientes(): ResultadoSiac<Int> {
        val pendientes = dao.getReportesPendientes()
        if (pendientes.isEmpty()) return ResultadoSiac.Exito(0, diagnostico = _ultimoDiagnostico.value)

        var enviados = 0
        var ultimoError: ResultadoSiac.Error? = null
        for (item in pendientes) {
            when (val res = enviarReportePendiente(item.idLocal)) {
                is ResultadoSiac.Exito -> if (res.datos.enviadoEnLinea) enviados++
                is ResultadoSiac.Error -> ultimoError = res
            }
        }
        return if (enviados > 0 || ultimoError == null) {
            ResultadoSiac.Exito(enviados, diagnostico = _ultimoDiagnostico.value)
        } else {
            ultimoError
        }
    }

    override suspend fun consultarEstatusPorFolio(
        folio: String,
        guardarEnHistorial: Boolean
    ): ResultadoSiac<EstatusReporteSiac> {
        val cleanFolio = folio.trim()
        if (cleanFolio.isEmpty()) {
            return ResultadoSiac.Error("Ingresa un folio SIAC válido.")
        }

        return try {
            val remote = soapClient.consultarEstatus(cleanFolio)
            _ultimoDiagnostico.value = remote.diagnostico
            val estatus = remote.data
                ?: return ResultadoSiac.Error(
                    "No se encontró información para el folio $cleanFolio.",
                    diagnostico = remote.diagnostico
                )

            if (guardarEnHistorial) {
                val existente = dao.getReporteByFolio(cleanFolio)
                val now = clock()
                if (existente != null) {
                    dao.updateReporte(
                        existente.copy(
                            estadoCodigo = estatus.estado.codigo,
                            estatusTexto = estatus.estatusTexto,
                            observaciones = estatus.observaciones,
                            fechaCaptura = estatus.fechaCaptura.ifEmpty { existente.fechaCaptura },
                            fechaModificacion = estatus.fechaModificacion,
                            ultimoHttpCode = remote.diagnostico.httpCode,
                            ultimoDetalleDiagnostico = remote.diagnostico.detalle,
                            actualizadoEnMillis = now
                        )
                    )
                } else {
                    dao.insertReporte(
                        ReporteLocalEntity(
                            folio = cleanFolio,
                            claveArea = "",
                            nombreArea = "Consulta SIAC",
                            claveServicio = "",
                            nombreServicio = "Seguimiento de folio",
                            claveColonia = "",
                            nombreColonia = "",
                            calle = "",
                            numero = "",
                            entrecalle1 = "",
                            entrecalle2 = "",
                            peticion = estatus.observaciones.ifEmpty { "Folio consultado manualmente" },
                            nombreSolicitante = "",
                            domicilioSolicitante = "",
                            telefono = "",
                            mail = "",
                            fotoUriLocal = null,
                            latitud = null,
                            longitud = null,
                            estadoCodigo = estatus.estado.codigo,
                            estatusTexto = estatus.estatusTexto,
                            observaciones = estatus.observaciones,
                            fechaCaptura = estatus.fechaCaptura,
                            fechaModificacion = estatus.fechaModificacion,
                            pendienteEnvio = false,
                            ultimoHttpCode = remote.diagnostico.httpCode,
                            ultimoDetalleDiagnostico = remote.diagnostico.detalle,
                            creadoEnMillis = now,
                            actualizadoEnMillis = now
                        )
                    )
                }
            }

            ResultadoSiac.Exito(estatus, desdeCache = false, diagnostico = remote.diagnostico)
        } catch (e: Exception) {
            val diag = extractDiagnostico("ConsultaEstatusReporteSIAC($cleanFolio)", e)
            _ultimoDiagnostico.value = diag
            ResultadoSiac.Error(diag.detalle, diagnostico = diag, causa = e)
        }
    }

    override suspend fun refrescarEstatusLocales(): ResultadoSiac<Int> {
        val folios = dao.getReportesConFolio()
        var actualizados = 0
        var ultimoError: ResultadoSiac.Error? = null
        for (item in folios) {
            val folio = item.folio ?: continue
            when (val res = consultarEstatusPorFolio(folio, guardarEnHistorial = true)) {
                is ResultadoSiac.Exito -> actualizados++
                is ResultadoSiac.Error -> ultimoError = res
            }
        }
        return if (actualizados > 0 || ultimoError == null) {
            ResultadoSiac.Exito(actualizados, diagnostico = _ultimoDiagnostico.value)
        } else {
            ultimoError
        }
    }

    override suspend fun obtenerReporteLocal(idLocal: Long): ReporteLocal? {
        return dao.getReporteById(idLocal)?.toDomain()
    }

    override suspend fun guardarPerfilCiudadano(perfil: PerfilCiudadano) {
        dao.upsertPerfilCiudadano(
            CiudadanoEntity(
                id = 1,
                nombre = perfil.nombre.trim(),
                apellidos = perfil.apellidos.trim(),
                correo = perfil.correo.trim(),
                telefono = perfil.telefono.trim(),
                direccion = perfil.direccion.trim()
            )
        )
    }

    override suspend fun obtenerPerfilCiudadano(): PerfilCiudadano? {
        return dao.getPerfilCiudadano()?.toDomain()
    }

    override suspend fun cerrarSesionCiudadano() {
        dao.clearPerfilCiudadano()
    }

    override fun esIncidenciaJumapa(descripcion: String): Boolean {
        val norm = normalizeText(descripcion)
        val keywords = listOf(
            "jumapa",
            "fuga de agua",
            "sin agua",
            "falta de agua",
            "agua potable",
            "toma de agua",
            "medidor de agua",
            "drenaje",
            "alcantarilla",
            "alcantarillado",
            "aguas negras",
            "tubo roto",
            "tuberia rota"
        )
        return keywords.any { norm.contains(it) }
    }

    private fun isCacheValid(lastUpdatedMillis: Long?): Boolean {
        if (lastUpdatedMillis == null) return false
        return (clock() - lastUpdatedMillis) < cacheTtlMillis
    }

    private fun extractDiagnostico(operacion: String, error: Exception): DiagnosticoSiac {
        return if (error is SiacHttpException) {
            error.diagnostico
        } else {
            DiagnosticoSiac(
                operacion = operacion,
                httpCode = null,
                exitoso = false,
                detalle = error.message ?: "Error desconocido al conectar con SIAC"
            )
        }
    }

    private fun normalizeText(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase().trim(), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    companion object {
        @Volatile
        private var INSTANCE: SiacRepository? = null

        fun getInstance(context: Context): SiacRepository {
            return INSTANCE ?: synchronized(this) {
                val appContext = context.applicationContext
                INSTANCE ?: SiacRepositoryImpl(
                    dao = AppReporteDatabase.getInstance(appContext).siacDao(),
                    catalogoRespaldo = CatalogoRespaldo(appContext)
                ).also { INSTANCE = it }
            }
        }
    }
}

private fun AreaEntity.toDomain() = AreaSiac(claveArea, nombreRaw, nombreLegible)
private fun AreaSiac.toEntity() = AreaEntity(claveArea, nombreRaw, nombreLegible)

private fun ServicioEntity.toDomain() = ServicioSiac(
    claveServicio = claveServicio,
    claveArea = claveArea,
    servicio = servicio,
    descripcion = descripcion,
    tiempoRespuesta = tiempoRespuesta,
    direccion = direccion,
    departamento = departamento
)

private fun ServicioSiac.toEntity() = ServicioEntity(
    claveServicio = claveServicio,
    claveArea = claveArea,
    servicio = servicio,
    descripcion = descripcion,
    tiempoRespuesta = tiempoRespuesta,
    direccion = direccion,
    departamento = departamento
)

private fun ColoniaEntity.toDomain() = ColoniaSiac(claveColonia, nombre)
private fun ColoniaSiac.toEntity() = ColoniaEntity(claveColonia, nombre)

private fun CiudadanoEntity.toDomain() = PerfilCiudadano(nombre, apellidos, correo, telefono, direccion)

private fun ReporteLocalEntity.toDomain() = ReporteLocal(
    idLocal = idLocal,
    folio = folio,
    claveArea = claveArea,
    nombreArea = nombreArea,
    claveServicio = claveServicio,
    nombreServicio = nombreServicio,
    claveColonia = claveColonia,
    nombreColonia = nombreColonia,
    calle = calle,
    numero = numero,
    entrecalle1 = entrecalle1,
    entrecalle2 = entrecalle2,
    peticion = peticion,
    nombreSolicitante = nombreSolicitante,
    domicilioSolicitante = domicilioSolicitante,
    telefono = telefono,
    mail = mail,
    fotoUriLocal = fotoUriLocal,
    latitud = latitud,
    longitud = longitud,
    estado = EstadoReporteSiac.fromCodigo(estadoCodigo, estatusTexto),
    estatusTexto = estatusTexto,
    observaciones = observaciones,
    fechaCaptura = fechaCaptura,
    fechaModificacion = fechaModificacion,
    pendienteEnvio = pendienteEnvio,
    ultimoHttpCode = ultimoHttpCode,
    ultimoDetalleDiagnostico = ultimoDetalleDiagnostico,
    creadoEnMillis = creadoEnMillis,
    actualizadoEnMillis = actualizadoEnMillis
)

private fun ReporteLocalEntity.toRequest() = ReporteSiacRequest(
    claveServicio = claveServicio,
    claveColonia = claveColonia,
    calle = calle,
    numero = numero,
    entrecalle1 = entrecalle1,
    entrecalle2 = entrecalle2,
    peticion = peticion,
    nombreSolicitante = nombreSolicitante,
    domicilioSolicitante = domicilioSolicitante,
    telefono = telefono,
    mail = mail,
    claveArea = claveArea,
    nombreArea = nombreArea,
    nombreServicio = nombreServicio,
    nombreColonia = nombreColonia,
    fotoUriLocal = fotoUriLocal,
    latitud = latitud,
    longitud = longitud
)

private fun ReporteSiacRequest.toEntity(
    folio: String?,
    estado: EstadoReporteSiac,
    estatusTexto: String,
    pendienteEnvio: Boolean,
    diagnostico: DiagnosticoSiac,
    nowMillis: Long
) = ReporteLocalEntity(
    folio = folio,
    claveArea = claveArea,
    nombreArea = nombreArea,
    claveServicio = claveServicio,
    nombreServicio = nombreServicio,
    claveColonia = claveColonia,
    nombreColonia = nombreColonia,
    calle = calle,
    numero = numero,
    entrecalle1 = entrecalle1,
    entrecalle2 = entrecalle2,
    peticion = peticion,
    nombreSolicitante = nombreSolicitante,
    domicilioSolicitante = domicilioSolicitante,
    telefono = telefono,
    mail = mail,
    fotoUriLocal = fotoUriLocal,
    latitud = latitud,
    longitud = longitud,
    estadoCodigo = estado.codigo,
    estatusTexto = estatusTexto,
    observaciones = "",
    fechaCaptura = "",
    fechaModificacion = "",
    pendienteEnvio = pendienteEnvio,
    ultimoHttpCode = diagnostico.httpCode,
    ultimoDetalleDiagnostico = diagnostico.detalle,
    creadoEnMillis = nowMillis,
    actualizadoEnMillis = nowMillis
)
