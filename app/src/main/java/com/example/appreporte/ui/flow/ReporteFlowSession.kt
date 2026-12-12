package com.example.appreporte.ui.flow

import com.example.appreporte.data.model.AreaSiac
import com.example.appreporte.data.model.ServicioSiac

/**
 * Sesión en memoria del flujo de captura. Se reinicia al iniciar un reporte
 * nuevo o al cancelar.
 */
object ReporteFlowSession {

    var borrador: ReporteBorrador = ReporteBorrador()
        private set

    fun nuevo(area: AreaSiac?, servicio: ServicioSiac?): ReporteBorrador {
        borrador = ReporteBorrador(area = area, servicio = servicio)
        return borrador
    }

    fun limpiar() {
        borrador = ReporteBorrador()
    }
}
