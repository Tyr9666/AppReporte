package com.example.appreporte.data.remote

import com.example.appreporte.data.model.EstadoReporteSiac
import com.example.appreporte.data.model.ReporteSiacRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiacSoapXmlAndParserTest {

    @Test
    fun `buildConsultaCatalogosEnvelope uses literal calveArea typo and escapes XML`() {
        val xml = SiacSoapXml.buildConsultaCatalogosEnvelope(
            nombreCatalogo = "catalogoServiciosxArea",
            claveArea = "106"
        )
        assertTrue(xml.contains("<nombreCatalogo>catalogoServiciosxArea</nombreCatalogo>"))
        assertTrue(xml.contains("<calveArea>106</calveArea>"))
        assertFalse(xml.contains("<claveArea>"))
    }

    @Test
    fun `buildRegistraReporteEnvelope escapes special XML characters`() {
        val xml = SiacSoapXml.buildRegistraReporteEnvelope(
            ReporteSiacRequest(
                claveServicio = "57",
                claveColonia = "47",
                calle = "Av. Tecnológico & Irrigación <Norte>",
                numero = "100",
                entrecalle1 = "Calle \"A\"",
                entrecalle2 = "Calle 'B'",
                peticion = "Luminaria apagada & cable suelto",
                nombreSolicitante = "Juan Pérez",
                domicilioSolicitante = "Centro #10",
                telefono = "4611234567",
                mail = "juan@example.com"
            )
        )
        assertTrue(xml.contains("Av. Tecnológico &amp; Irrigación &lt;Norte&gt;"))
        assertTrue(xml.contains("Calle &quot;A&quot;"))
        assertTrue(xml.contains("Calle &apos;B&apos;"))
    }

    @Test
    fun `extractResultText parses SOAP response and throws on SOAP Fault`() {
        val soap = """
            <?xml version="1.0" encoding="utf-8"?>
            <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
              <soap:Body>
                <ConsultaCatalogosSIACResponse xmlns="http://siacApp.gob/">
                  <ConsultaCatalogosSIACResult>{"Table":[{"claveArea":106,"nombre":"ReportedeAseoPublico"}]}</ConsultaCatalogosSIACResult>
                </ConsultaCatalogosSIACResponse>
              </soap:Body>
            </soap:Envelope>
        """.trimIndent()

        val json = SiacSoapXml.extractResultText(soap, "ConsultaCatalogosSIACResult")
        val areas = SiacJsonParser.parseAreas(json)
        assertEquals(1, areas.size)
        assertEquals("106", areas[0].claveArea)
        assertEquals("Aseo Público", areas[0].nombreLegible)
    }

    @Test(expected = SiacSoapFaultException::class)
    fun `extractResultText throws SiacSoapFaultException on soap fault`() {
        val faultXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
              <soap:Body>
                <soap:Fault>
                  <faultcode>soap:Server</faultcode>
                  <faultstring>Error en parámetro</faultstring>
                </soap:Fault>
              </soap:Body>
            </soap:Envelope>
        """.trimIndent()
        SiacSoapXml.extractResultText(faultXml, "ConsultaCatalogosSIACResult")
    }

    @Test
    fun `parseServicios handles null tiempoRespuesta and trims trailing spaces`() {
        val json = """
            {
              "Table": [
                {
                  "claveServicio": 157,
                  "servicio": "REHABILITACIÓN DE ÁREA VERDE ",
                  "descripcion": " REHABILITACIÓN DE ÁREA VERDE ",
                  "tiempoRespuesta": null,
                  "Direccion": "DIRECCIÓN GENERAL",
                  "Departamento": "PARQUES Y JARDINES"
                },
                {
                  "claveServicio": 57,
                  "servicio": "INSPECCION",
                  "descripcion": "LOTE BALDIO",
                  "tiempoRespuesta": "5    ",
                  "Direccion": "DIRECCIÓN GENERAL",
                  "Departamento": "ASEO PÚBLICO"
                }
              ]
            }
        """.trimIndent()

        val servicios = SiacJsonParser.parseServicios(json, "105")
        assertEquals(2, servicios.size)
        assertEquals("REHABILITACIÓN DE ÁREA VERDE", servicios[0].servicio)
        assertNull(servicios[0].tiempoRespuesta)
        assertEquals("5", servicios[1].tiempoRespuesta)
    }

    @Test
    fun `parseColonias filters dummy claveColonia 1 and trims names`() {
        val json = """
            {
              "Table": [
                {"claveColonia": 1, "Colonia": " SELECCIONE UNA COLONIA"},
                {"claveColonia": 47, "Colonia": " 10 DE ABRIL "}
              ]
            }
        """.trimIndent()

        val colonias = SiacJsonParser.parseColonias(json)
        assertEquals(1, colonias.size)
        assertEquals("47", colonias[0].claveColonia)
        assertEquals("10 DE ABRIL", colonias[0].nombre)
    }

    @Test
    fun `parseEstatus handles fecha Captura with space and multiple rows`() {
        val json = """
            {
              "Table": [
                {
                  "claveReporte": 49294,
                  "estatus": 3,
                  "fecha Captura": "2023-05-31T12:17:36.563",
                  "estatus1": "TERMINADO",
                  "Observaciones": "",
                  "fechaModificacion": "2023-05-31T12:56:27.667"
                },
                {
                  "claveReporte": 49294,
                  "estatus": 3,
                  "fecha Captura": "2023-05-31T12:17:36.563",
                  "estatus1": "TERMINADO",
                  "Observaciones": "LISTO YA QUEDO !!!",
                  "fechaModificacion": "2023-05-31T12:56:27.667"
                }
              ]
            }
        """.trimIndent()

        val estatus = SiacJsonParser.parseEstatus(json, "49294")!!
        assertEquals("49294", estatus.folio)
        assertEquals(EstadoReporteSiac.TERMINADO, estatus.estado)
        assertEquals("2023-05-31T12:17:36.563", estatus.fechaCaptura)
        assertEquals("LISTO YA QUEDO !!!", estatus.observaciones)
    }

    @Test
    fun `parseRegistroFolio extracts Column1`() {
        val folio = SiacJsonParser.parseRegistroFolio("""{"Table":[{"Column1":98765}]}""")
        assertEquals("98765", folio)
    }
}
