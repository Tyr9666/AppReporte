package com.example.appreporte.data.remote

/**
 * Constantes oficiales del WebService SOAP de SIAC Celaya y redirección JUMAPA.
 */
object SiacSoapConfig {
    const val DEFAULT_ENDPOINT_URL = "http://td.celaya.biz:9095/WebService.asmx"
    const val NAMESPACE = "http://siacApp.gob/"

    const val SOAP_ACTION_CONSULTA_CATALOGOS = "http://siacApp.gob/ConsultaCatalogosSIAC"
    const val SOAP_ACTION_REGISTRA_REPORTE = "http://siacApp.gob/RegistraReporteSIAC"
    const val SOAP_ACTION_CONSULTA_ESTATUS = "http://siacApp.gob/ConsultaEstatusReporteSIAC"

    const val CATALOGO_AREAS = "catalogoAreas"
    const val CATALOGO_SERVICIOS_POR_AREA = "catalogoServiciosxArea"
    const val CATALOGO_COLONIAS = "catalogoColonias"

    const val JUMAPA_PORTAL_URL = "http://ventanillavirtual.jumapacelaya.gob.mx/noagua"

    const val CACHE_TTL_MILLIS = 12L * 60L * 60L * 1000L // 12 horas
}
