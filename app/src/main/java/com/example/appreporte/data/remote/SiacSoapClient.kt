package com.example.appreporte.data.remote

import com.example.appreporte.data.model.AreaSiac
import com.example.appreporte.data.model.ColoniaSiac
import com.example.appreporte.data.model.DiagnosticoSiac
import com.example.appreporte.data.model.EstatusReporteSiac
import com.example.appreporte.data.model.ReporteSiacRequest
import com.example.appreporte.data.model.ServicioSiac
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

data class SiacCallResult<T>(
    val data: T,
    val diagnostico: DiagnosticoSiac
)

class SiacHttpException(
    val httpCode: Int?,
    val diagnostico: DiagnosticoSiac,
    message: String,
    cause: Throwable? = null
) : IOException(message, cause)

/**
 * Cliente SOAP sobre OkHttp para el WebService ASMX de SIAC Celaya.
 */
class SiacSoapClient(
    private val endpointUrl: String = SiacSoapConfig.DEFAULT_ENDPOINT_URL,
    private val httpClient: OkHttpClient = defaultOkHttpClient()
) {

    suspend fun fetchAreas(): SiacCallResult<List<AreaSiac>> {
        val envelope = SiacSoapXml.buildConsultaCatalogosEnvelope(
            nombreCatalogo = SiacSoapConfig.CATALOGO_AREAS,
            claveArea = ""
        )
        return executeSoapCall(
            operacion = "ConsultaCatalogosSIAC(catalogoAreas)",
            soapAction = SiacSoapConfig.SOAP_ACTION_CONSULTA_CATALOGOS,
            envelopeXml = envelope,
            resultTagName = "ConsultaCatalogosSIACResult"
        ) { jsonText ->
            SiacJsonParser.parseAreas(jsonText)
        }
    }

    suspend fun fetchServiciosPorArea(claveArea: String): SiacCallResult<List<ServicioSiac>> {
        val envelope = SiacSoapXml.buildConsultaCatalogosEnvelope(
            nombreCatalogo = SiacSoapConfig.CATALOGO_SERVICIOS_POR_AREA,
            claveArea = claveArea
        )
        return executeSoapCall(
            operacion = "ConsultaCatalogosSIAC(catalogoServiciosxArea:$claveArea)",
            soapAction = SiacSoapConfig.SOAP_ACTION_CONSULTA_CATALOGOS,
            envelopeXml = envelope,
            resultTagName = "ConsultaCatalogosSIACResult"
        ) { jsonText ->
            SiacJsonParser.parseServicios(jsonText, claveArea)
        }
    }

    suspend fun fetchColonias(): SiacCallResult<List<ColoniaSiac>> {
        val envelope = SiacSoapXml.buildConsultaCatalogosEnvelope(
            nombreCatalogo = SiacSoapConfig.CATALOGO_COLONIAS,
            claveArea = ""
        )
        return executeSoapCall(
            operacion = "ConsultaCatalogosSIAC(catalogoColonias)",
            soapAction = SiacSoapConfig.SOAP_ACTION_CONSULTA_CATALOGOS,
            envelopeXml = envelope,
            resultTagName = "ConsultaCatalogosSIACResult"
        ) { jsonText ->
            SiacJsonParser.parseColonias(jsonText)
        }
    }

    suspend fun registrarReporte(request: ReporteSiacRequest): SiacCallResult<String> {
        val envelope = SiacSoapXml.buildRegistraReporteEnvelope(request)
        return executeSoapCall(
            operacion = "RegistraReporteSIAC",
            soapAction = SiacSoapConfig.SOAP_ACTION_REGISTRA_REPORTE,
            envelopeXml = envelope,
            resultTagName = "RegistraReporteSIACResult"
        ) { jsonText ->
            SiacJsonParser.parseRegistroFolio(jsonText)
        }
    }

    suspend fun consultarEstatus(folio: String): SiacCallResult<EstatusReporteSiac?> {
        val envelope = SiacSoapXml.buildConsultaEstatusEnvelope(folio)
        return executeSoapCall(
            operacion = "ConsultaEstatusReporteSIAC($folio)",
            soapAction = SiacSoapConfig.SOAP_ACTION_CONSULTA_ESTATUS,
            envelopeXml = envelope,
            resultTagName = "ConsultaEstatusReporteSIACResult"
        ) { jsonText ->
            SiacJsonParser.parseEstatus(jsonText, folio)
        }
    }

    private suspend fun <T> executeSoapCall(
        operacion: String,
        soapAction: String,
        envelopeXml: String,
        resultTagName: String,
        parser: (String) -> T
    ): SiacCallResult<T> = withContext(Dispatchers.IO) {
        val mediaType = "text/xml; charset=utf-8".toMediaType()
        val requestBody = envelopeXml.toRequestBody(mediaType)
        val request = Request.Builder()
            .url(endpointUrl)
            .post(requestBody)
            .header("Content-Type", "text/xml; charset=utf-8")
            .header("SOAPAction", "\"$soapAction\"")
            .build()

        var responseCode: Int? = null
        try {
            httpClient.newCall(request).execute().use { response ->
                responseCode = response.code
                val bodyText = response.body?.string().orEmpty()

                if (!response.isSuccessful) {
                    val diag = DiagnosticoSiac(
                        operacion = operacion,
                        httpCode = responseCode,
                        exitoso = false,
                        detalle = "Error HTTP $responseCode del servidor SIAC. ${bodyText.take(240)}".trim()
                    )
                    throw SiacHttpException(responseCode, diag, diag.detalle)
                }

                val resultJson = SiacSoapXml.extractResultText(bodyText, resultTagName)
                val parsed = parser(resultJson)
                val diag = DiagnosticoSiac(
                    operacion = operacion,
                    httpCode = responseCode,
                    exitoso = true,
                    detalle = "Respuesta HTTP $responseCode OK"
                )
                SiacCallResult(data = parsed, diagnostico = diag)
            }
        } catch (e: SiacHttpException) {
            throw e
        } catch (e: SiacSoapFaultException) {
            val diag = DiagnosticoSiac(
                operacion = operacion,
                httpCode = responseCode,
                exitoso = false,
                detalle = "SOAP Fault SIAC: ${e.message}"
            )
            throw SiacHttpException(responseCode, diag, diag.detalle, e)
        } catch (e: Exception) {
            val diag = DiagnosticoSiac(
                operacion = operacion,
                httpCode = responseCode,
                exitoso = false,
                detalle = e.message ?: "Error de conexión o parseo con SIAC"
            )
            throw SiacHttpException(responseCode, diag, diag.detalle, e)
        }
    }

    companion object {
        fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build()
        }
    }
}
