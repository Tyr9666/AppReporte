package com.example.appreporte.data.remote

import com.example.appreporte.data.model.ReporteSiacRequest
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Construcción segura de sobres SOAP 1.1 y extracción del texto JSON contenido en el XML de respuesta.
 */
object SiacSoapXml {

    fun buildConsultaCatalogosEnvelope(
        nombreCatalogo: String,
        claveArea: String = ""
    ): String {
        // IMPORTANTE: El WSDL oficial define el parámetro con el typo literal "calveArea".
        return wrapEnvelope(
            """
            |<ConsultaCatalogosSIAC xmlns="${SiacSoapConfig.NAMESPACE}">
            |  <nombreCatalogo>${escapeXml(nombreCatalogo)}</nombreCatalogo>
            |  <calveArea>${escapeXml(claveArea)}</calveArea>
            |</ConsultaCatalogosSIAC>
            """.trimMargin()
        )
    }

    fun buildRegistraReporteEnvelope(request: ReporteSiacRequest): String {
        return wrapEnvelope(
            """
            |<RegistraReporteSIAC xmlns="${SiacSoapConfig.NAMESPACE}">
            |  <claveServicio>${escapeXml(request.claveServicio)}</claveServicio>
            |  <claveColonia>${escapeXml(request.claveColonia)}</claveColonia>
            |  <calle>${escapeXml(request.calle)}</calle>
            |  <numero>${escapeXml(request.numero)}</numero>
            |  <entrecalle1>${escapeXml(request.entrecalle1)}</entrecalle1>
            |  <entrecalle2>${escapeXml(request.entrecalle2)}</entrecalle2>
            |  <peticion>${escapeXml(request.peticion)}</peticion>
            |  <nombreSolicitante>${escapeXml(request.nombreSolicitante)}</nombreSolicitante>
            |  <domicilioSolicitante>${escapeXml(request.domicilioSolicitante)}</domicilioSolicitante>
            |  <telefono>${escapeXml(request.telefono)}</telefono>
            |  <mail>${escapeXml(request.mail)}</mail>
            |</RegistraReporteSIAC>
            """.trimMargin()
        )
    }

    fun buildConsultaEstatusEnvelope(folio: String): String {
        return wrapEnvelope(
            """
            |<ConsultaEstatusReporteSIAC xmlns="${SiacSoapConfig.NAMESPACE}">
            |  <Column1>${escapeXml(folio.trim())}</Column1>
            |</ConsultaEstatusReporteSIAC>
            """.trimMargin()
        )
    }

    /**
     * Extrae el contenido de `<*Result>` dentro de la respuesta SOAP XML,
     * o lanza [SiacSoapFaultException] si el servidor devolvió un `<soap:Fault>`.
     */
    fun extractResultText(soapXml: String, resultTagName: String): String {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val builder = factory.newDocumentBuilder()
        val document = builder.parse(InputSource(StringReader(soapXml)))

        val faultNodes = document.getElementsByTagNameNS("*", "Fault")
        if (faultNodes.length > 0) {
            val faultEl = faultNodes.item(0) as? Element
            val faultString = faultEl?.getElementsByTagName("faultstring")?.item(0)?.textContent
                ?: faultEl?.textContent
                ?: "SOAP Fault desconocido"
            throw SiacSoapFaultException(faultString.trim())
        }

        // Busca por nombre local (ignorando namespace por compatibilidad con ASMX)
        val resultNodes = document.getElementsByTagNameNS("*", resultTagName)
        if (resultNodes.length > 0) {
            return resultNodes.item(0).textContent?.trim().orEmpty()
        }

        val fallbackNodes = document.getElementsByTagName(resultTagName)
        if (fallbackNodes.length > 0) {
            return fallbackNodes.item(0).textContent?.trim().orEmpty()
        }

        throw IllegalStateException("No se encontró el nodo '$resultTagName' en la respuesta SOAP.")
    }

    fun escapeXml(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    // Filtra caracteres de control no válidos en XML 1.0
                    val code = ch.code
                    if (code == 0x9 || code == 0xA || code == 0xD || code >= 0x20) {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun wrapEnvelope(bodyContent: String): String {
        return """<?xml version="1.0" encoding="utf-8"?>
<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
  <soap:Body>
$bodyContent
  </soap:Body>
</soap:Envelope>"""
    }
}

class SiacSoapFaultException(message: String) : RuntimeException(message)
