package com.example.appreporte.data.remote

import com.example.appreporte.data.model.EstadoReporteSiac
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Prueba de solo lectura contra el servidor real de SIAC Celaya (`http://td.celaya.biz:9095/WebService.asmx`).
 * No ejecuta `RegistraReporteSIAC` para no generar folios basura en el sistema municipal.
 */
class SiacLiveEndpointTest {

    private val client = SiacSoapClient()

    @Test
    fun `live SIAC returns areas, servicios por area, colonias and status 49294`() = runTest {
        val areasRes = client.fetchAreas()
        assertTrue(areasRes.diagnostico.exitoso)
        assertEquals(200, areasRes.diagnostico.httpCode)
        assertTrue("Se esperaban áreas SIAC", areasRes.data.isNotEmpty())

        val firstArea = areasRes.data.first()
        val serviciosRes = client.fetchServiciosPorArea(firstArea.claveArea)
        assertTrue(serviciosRes.diagnostico.exitoso)
        assertTrue(
            "Se esperaban servicios para área ${firstArea.claveArea}",
            serviciosRes.data.isNotEmpty()
        )

        val coloniasRes = client.fetchColonias()
        assertTrue(coloniasRes.diagnostico.exitoso)
        assertTrue("Se esperaban colonias", coloniasRes.data.isNotEmpty())
        assertFalse(
            "No debe incluir el placeholder claveColonia=1",
            coloniasRes.data.any { it.claveColonia == "1" }
        )

        val estatusRes = client.consultarEstatus("49294")
        assertTrue(estatusRes.diagnostico.exitoso)
        assertNotNull(estatusRes.data)
        assertEquals("49294", estatusRes.data?.folio)
        assertEquals(EstadoReporteSiac.TERMINADO, estatusRes.data?.estado)
    }
}
