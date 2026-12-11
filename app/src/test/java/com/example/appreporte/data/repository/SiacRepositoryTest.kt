package com.example.appreporte.data.repository

import com.example.appreporte.data.local.AreaEntity
import com.example.appreporte.data.local.CatalogoMetaEntity
import com.example.appreporte.data.local.CiudadanoEntity
import com.example.appreporte.data.local.ColoniaEntity
import com.example.appreporte.data.local.ReporteLocalEntity
import com.example.appreporte.data.local.ServicioEntity
import com.example.appreporte.data.local.SiacDao
import com.example.appreporte.data.model.EstadoReporteSiac
import com.example.appreporte.data.model.ReporteSiacRequest
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.remote.SiacSoapClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SiacRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var dao: FakeSiacDao
    private var nowMillis = 1_000_000L
    private lateinit var repo: SiacRepositoryImpl

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        dao = FakeSiacDao()
        val client = SiacSoapClient(endpointUrl = server.url("/WebService.asmx").toString())
        repo = SiacRepositoryImpl(dao = dao, soapClient = client, clock = { nowMillis })
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun `obtenerAreas caches response and serves from cache on second call`() = runTest {
        server.enqueue(
            soapResponse(
                "ConsultaCatalogosSIACResult",
                """{"Table":[{"claveArea":106,"nombre":"ReportedeAseoPublico"}]}"""
            )
        )

        val first = repo.obtenerAreas() as ResultadoSiac.Exito
        assertFalse(first.desdeCache)
        assertEquals(1, first.datos.size)
        assertEquals(1, server.requestCount)

        val second = repo.obtenerAreas() as ResultadoSiac.Exito
        assertTrue(second.desdeCache)
        assertEquals(1, second.datos.size)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `registrarReporte saves offline on HTTP 400 and syncs when server recovers`() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("Bad Request"))
        server.enqueue(
            soapResponse(
                "RegistraReporteSIACResult",
                """{"Table":[{"Column1":55443}]}"""
            )
        )

        val request = ReporteSiacRequest(
            claveServicio = "57",
            claveColonia = "47",
            calle = "Calle Hidalgo",
            numero = "120",
            peticion = "Bache grande",
            nombreSolicitante = "Ana López",
            domicilioSolicitante = "Calle Hidalgo 120",
            claveArea = "106",
            nombreArea = "Aseo Público",
            nombreServicio = "INSPECCION",
            nombreColonia = "10 DE ABRIL"
        )

        val offlineResult = repo.registrarReporte(request, guardarOfflineSiFalla = true) as ResultadoSiac.Exito
        assertFalse(offlineResult.datos.enviadoEnLinea)
        assertNull(offlineResult.datos.folio)
        assertEquals(400, offlineResult.datos.diagnostico.httpCode)
        assertEquals(1, repo.reportesPendientesCount.first())

        val syncResult = repo.sincronizarPendientes() as ResultadoSiac.Exito
        assertEquals(1, syncResult.datos)
        assertEquals(0, repo.reportesPendientesCount.first())

        val guardados = repo.reportesLocales.first()
        assertEquals(1, guardados.size)
        assertEquals("55443", guardados[0].folio)
        assertEquals(EstadoReporteSiac.NUEVO, guardados[0].estado)
    }

    @Test
    fun `buscarColoniaCercana matches geocoder text ignoring accents and prefix`() = runTest {
        server.enqueue(
            soapResponse(
                "ConsultaCatalogosSIACResult",
                """{"Table":[{"claveColonia":1,"Colonia":" SELECCIONE UNA COLONIA"},{"claveColonia":12,"Colonia":"ALAMEDA"},{"claveColonia":75,"Colonia":"1RA. FRACCION DE CRESPO"}]}"""
            )
        )

        val match = repo.buscarColoniaCercana("Col. Alameda")
        assertNotNull(match)
        assertEquals("12", match?.claveColonia)
    }

    @Test
    fun `esIncidenciaJumapa detects water and drainage keywords`() {
        assertTrue(repo.esIncidenciaJumapa("Hay una fuga de agua potable en la esquina"))
        assertTrue(repo.esIncidenciaJumapa("Alcantarilla tapada con aguas negras"))
        assertFalse(repo.esIncidenciaJumapa("Luminaria apagada frente al parque"))
    }

    private fun soapResponse(resultTag: String, jsonPayload: String): MockResponse {
        val opName = resultTag.removeSuffix("Result")
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
              <soap:Body>
                <${opName}Response xmlns="http://siacApp.gob/">
                  <$resultTag>$jsonPayload</$resultTag>
                </${opName}Response>
              </soap:Body>
            </soap:Envelope>
        """.trimIndent()
        return MockResponse().setResponseCode(200).setBody(xml)
    }

    private class FakeSiacDao : SiacDao {
        private var areas = emptyList<AreaEntity>()
        private val servicios = mutableMapOf<String, List<ServicioEntity>>()
        private var colonias = emptyList<ColoniaEntity>()
        private val meta = mutableMapOf<String, Long>()
        private val reportes = MutableStateFlow<List<ReporteLocalEntity>>(emptyList())
        private val perfil = MutableStateFlow<CiudadanoEntity?>(null)
        private var nextId = 1L

        override suspend fun getAreas() = areas
        override suspend fun insertAreas(areas: List<AreaEntity>) { this.areas = areas }
        override suspend fun clearAreas() { this.areas = emptyList() }
        override suspend fun replaceAreas(areas: List<AreaEntity>, timestampMillis: Long) {
            this.areas = areas
            meta["areas"] = timestampMillis
        }

        override suspend fun getServiciosPorArea(claveArea: String) = servicios[claveArea].orEmpty()
        override suspend fun insertServicios(servicios: List<ServicioEntity>) {
            servicios.groupBy { it.claveArea }.forEach { (k, v) -> this.servicios[k] = v }
        }
        override suspend fun clearServiciosPorArea(claveArea: String) { servicios.remove(claveArea) }
        override suspend fun replaceServiciosPorArea(
            claveArea: String,
            servicios: List<ServicioEntity>,
            timestampMillis: Long
        ) {
            this.servicios[claveArea] = servicios
            meta["servicios_$claveArea"] = timestampMillis
        }

        override suspend fun getColonias() = colonias
        override suspend fun insertColonias(colonias: List<ColoniaEntity>) { this.colonias = colonias }
        override suspend fun clearColonias() { this.colonias = emptyList() }
        override suspend fun replaceColonias(colonias: List<ColoniaEntity>, timestampMillis: Long) {
            this.colonias = colonias
            meta["colonias"] = timestampMillis
        }

        override suspend fun getCatalogoTimestamp(catalogoKey: String) = meta[catalogoKey]
        override suspend fun upsertCatalogoMeta(meta: CatalogoMetaEntity) {
            this.meta[meta.catalogoKey] = meta.actualizadoEnMillis
        }

        override fun observeReportesLocales(): Flow<List<ReporteLocalEntity>> = reportes
        override fun observePendientesCount(): Flow<Int> =
            reportes.map { list -> list.count { it.pendienteEnvio } }

        override suspend fun getReportesPendientes() = reportes.value.filter { it.pendienteEnvio }
        override suspend fun getReportesConFolio() =
            reportes.value.filter { !it.pendienteEnvio && !it.folio.isNullOrBlank() }

        override suspend fun getReporteById(idLocal: Long) =
            reportes.value.firstOrNull { it.idLocal == idLocal }

        override suspend fun getReporteByFolio(folio: String) =
            reportes.value.firstOrNull { it.folio == folio }

        override suspend fun insertReporte(reporte: ReporteLocalEntity): Long {
            val id = if (reporte.idLocal == 0L) nextId++ else reporte.idLocal
            val saved = reporte.copy(idLocal = id)
            reportes.value = reportes.value.filterNot { it.idLocal == id } + saved
            return id
        }

        override suspend fun updateReporte(reporte: ReporteLocalEntity) {
            reportes.value = reportes.value.map { if (it.idLocal == reporte.idLocal) reporte else it }
        }

        override fun observePerfilCiudadano(): Flow<CiudadanoEntity?> = perfil
        override suspend fun getPerfilCiudadano() = perfil.value
        override suspend fun upsertPerfilCiudadano(perfil: CiudadanoEntity) { this.perfil.value = perfil }
        override suspend fun clearPerfilCiudadano() { this.perfil.value = null }
    }
}
