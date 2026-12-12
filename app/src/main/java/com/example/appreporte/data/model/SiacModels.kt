package com.example.appreporte.data.model

/**
 * Área municipal devuelta por SIAC (`catalogoAreas`).
 */
data class AreaSiac(
    val claveArea: String,
    val nombreRaw: String,
    val nombreLegible: String
)

/**
 * Servicio municipal devuelto por SIAC (`catalogoServiciosxArea`).
 */
data class ServicioSiac(
    val claveServicio: String,
    val claveArea: String,
    val servicio: String,
    val descripcion: String,
    val tiempoRespuesta: String?,
    val direccion: String,
    val departamento: String
)

/**
 * Colonia válida de Celaya devuelta por SIAC (`catalogoColonias`).
 */
data class ColoniaSiac(
    val claveColonia: String,
    val nombre: String
)

/**
 * Datos requeridos por `RegistraReporteSIAC` en el WSDL oficial.
 */
data class ReporteSiacRequest(
    val claveServicio: String,
    val claveColonia: String,
    val calle: String,
    val numero: String = "S/N",
    val entrecalle1: String = "",
    val entrecalle2: String = "",
    val peticion: String,
    val nombreSolicitante: String,
    val domicilioSolicitante: String,
    val telefono: String = "",
    val mail: String = "",
    // Metadatos locales útiles para la UI (no se envían al SOAP de SIAC)
    val claveArea: String = "",
    val nombreArea: String = "",
    val nombreServicio: String = "",
    val nombreColonia: String = "",
    val fotoUriLocal: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null
)

/**
 * Estados oficiales del catálogo SIAC + estado local pendiente de envío.
 */
enum class EstadoReporteSiac(val codigo: Int, val etiqueta: String) {
    PENDIENTE_ENVIO(0, "Pendiente de envío"),
    NUEVO(1, "NUEVO"),
    EN_PROCESO(2, "EN PROCESO"),
    TERMINADO(3, "TERMINADO"),
    NO_PROCEDE(4, "NO PROCEDE"),
    PENDIENTE_ENRUTAR(5, "Recibido, pendiente de enrutar"),
    DESCONOCIDO(-1, "DESCONOCIDO");

    companion object {
        fun fromCodigo(codigo: Int?, estatusTexto: String? = null): EstadoReporteSiac {
            return entries.firstOrNull { it.codigo == codigo } ?: when (estatusTexto?.trim()?.uppercase()) {
                "NUEVO" -> NUEVO
                "EN PROCESO", "EN_PROCESO" -> EN_PROCESO
                "TERMINADO", "RESUELTO" -> TERMINADO
                "NO PROCEDE", "NO_PROCEDE" -> NO_PROCEDE
                "RECIBIDO, PENDIENTE DE ENRUTAR" -> PENDIENTE_ENRUTAR
                else -> DESCONOCIDO
            }
        }
    }
}

/**
 * Respuesta parseada de `ConsultaEstatusReporteSIAC`.
 */
data class EstatusReporteSiac(
    val folio: String,
    val estado: EstadoReporteSiac,
    val estatusTexto: String,
    val observaciones: String,
    val fechaCaptura: String,
    val fechaModificacion: String
)

/**
 * Información técnica de la última petición HTTP/SOAP para la tarjeta "Diagnóstico SIAC".
 */
data class DiagnosticoSiac(
    val operacion: String,
    val httpCode: Int?,
    val exitoso: Boolean,
    val detalle: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

/**
 * Resultado del registro de un reporte (puede quedar en línea con folio o guardado offline).
 */
data class ResultadoRegistroReporte(
    val idLocal: Long,
    val folio: String?,
    val enviadoEnLinea: Boolean,
    val diagnostico: DiagnosticoSiac
)

/**
 * Reporte guardado localmente en Room (incluye enviados con folio y pendientes offline).
 */
data class ReporteLocal(
    val idLocal: Long = 0,
    val folio: String?,
    val claveArea: String,
    val nombreArea: String,
    val claveServicio: String,
    val nombreServicio: String,
    val claveColonia: String,
    val nombreColonia: String,
    val calle: String,
    val numero: String,
    val entrecalle1: String,
    val entrecalle2: String,
    val peticion: String,
    val nombreSolicitante: String,
    val domicilioSolicitante: String,
    val telefono: String,
    val mail: String,
    val fotoUriLocal: String?,
    val latitud: Double?,
    val longitud: Double?,
    val estado: EstadoReporteSiac,
    val estatusTexto: String,
    val observaciones: String,
    val fechaCaptura: String,
    val fechaModificacion: String,
    val pendienteEnvio: Boolean,
    val ultimoHttpCode: Int?,
    val ultimoDetalleDiagnostico: String?,
    val creadoEnMillis: Long,
    val actualizadoEnMillis: Long
)

/**
 * Datos del ciudadano almacenados localmente para no pedirlos en cada reporte.
 */
data class PerfilCiudadano(
    val nombre: String,
    val apellidos: String,
    val correo: String,
    val telefono: String,
    val direccion: String
) {
    val nombreCompleto: String
        get() = listOf(nombre.trim(), apellidos.trim()).filter { it.isNotEmpty() }.joinToString(" ")
}

/**
 * Wrapper estándar de respuesta para la capa de UI / ViewModels.
 */
sealed class ResultadoSiac<out T> {
    data class Exito<T>(
        val datos: T,
        val desdeCache: Boolean = false,
        val diagnostico: DiagnosticoSiac? = null
    ) : ResultadoSiac<T>()

    data class Error(
        val mensaje: String,
        val diagnostico: DiagnosticoSiac? = null,
        val causa: Throwable? = null
    ) : ResultadoSiac<Nothing>()
}
