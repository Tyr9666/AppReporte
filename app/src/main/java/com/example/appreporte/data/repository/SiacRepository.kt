package com.example.appreporte.data.repository

import com.example.appreporte.data.model.AreaSiac
import com.example.appreporte.data.model.ColoniaSiac
import com.example.appreporte.data.model.DiagnosticoSiac
import com.example.appreporte.data.model.EstatusReporteSiac
import com.example.appreporte.data.model.PerfilCiudadano
import com.example.appreporte.data.model.ReporteLocal
import com.example.appreporte.data.model.ReporteSiacRequest
import com.example.appreporte.data.model.ResultadoRegistroReporte
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.model.ServicioSiac
import com.example.appreporte.data.remote.SiacSoapConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Contrato principal del módulo de Datos y SIAC (Inciso A).
 * Consumido por los módulos B (IA), C (Flujo de reporte) y D (Inicio, Mis Reportes, Detalle y JUMAPA).
 */
interface SiacRepository {

    val reportesLocales: Flow<List<ReporteLocal>>
    val reportesPendientesCount: Flow<Int>
    val perfilCiudadano: Flow<PerfilCiudadano?>
    val ultimoDiagnostico: StateFlow<DiagnosticoSiac?>

    val jumapaPortalUrl: String
        get() = SiacSoapConfig.JUMAPA_PORTAL_URL

    suspend fun obtenerAreas(forzarRecarga: Boolean = false): ResultadoSiac<List<AreaSiac>>

    suspend fun obtenerServiciosPorArea(
        claveArea: String,
        forzarRecarga: Boolean = false
    ): ResultadoSiac<List<ServicioSiac>>

    suspend fun obtenerColonias(forzarRecarga: Boolean = false): ResultadoSiac<List<ColoniaSiac>>

    /**
     * Busca la colonia más parecida en el catálogo SIAC (útil para emparejar el resultado del Geocoder GPS).
     */
    suspend fun buscarColoniaCercana(nombreAproximado: String): ColoniaSiac?

    /**
     * Envía el reporte a SIAC (`RegistraReporteSIAC`).
     * Si [guardarOfflineSiFalla] es true y no hay red o falla el servidor, lo guarda en Room como pendiente.
     */
    suspend fun registrarReporte(
        request: ReporteSiacRequest,
        guardarOfflineSiFalla: Boolean = true
    ): ResultadoSiac<ResultadoRegistroReporte>

    /**
     * Guarda localmente un reporte recibido sin enviarlo al SIAC (estado PENDIENTE_ENRUTAR).
     */
    suspend fun guardarReporteSinEnvio(request: ReporteSiacRequest): ResultadoSiac<Long>

    /**
     * Reintenta enviar un reporte guardado localmente como pendiente de envío.
     */
    suspend fun enviarReportePendiente(idLocal: Long): ResultadoSiac<ResultadoRegistroReporte>

    /**
     * Sincroniza todos los reportes pendientes en Room. Devuelve el número de reportes enviados con éxito.
     */
    suspend fun sincronizarPendientes(): ResultadoSiac<Int>

    /**
     * Consulta el estatus en vivo (`ConsultaEstatusReporteSIAC`) por folio y actualiza Room si aplica.
     */
    suspend fun consultarEstatusPorFolio(
        folio: String,
        guardarEnHistorial: Boolean = true
    ): ResultadoSiac<EstatusReporteSiac>

    /**
     * Actualiza el estatus de todos los folios guardados localmente. Devuelve cuántos se actualizaron.
     */
    suspend fun refrescarEstatusLocales(): ResultadoSiac<Int>

    suspend fun obtenerReporteLocal(idLocal: Long): ReporteLocal?

    suspend fun guardarPerfilCiudadano(perfil: PerfilCiudadano)

    suspend fun obtenerPerfilCiudadano(): PerfilCiudadano?

    suspend fun cerrarSesionCiudadano()

    /**
     * Detecta si la descripción corresponde a agua/fugas/drenaje que debe redirigirse a JUMAPA.
     */
    fun esIncidenciaJumapa(descripcion: String): Boolean
}
