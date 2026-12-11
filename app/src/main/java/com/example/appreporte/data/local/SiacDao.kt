package com.example.appreporte.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SiacDao {

    // --- Catálogo de Áreas ---
    @Query("SELECT * FROM siac_areas ORDER BY nombreLegible ASC")
    suspend fun getAreas(): List<AreaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAreas(areas: List<AreaEntity>)

    @Query("DELETE FROM siac_areas")
    suspend fun clearAreas()

    @Transaction
    suspend fun replaceAreas(areas: List<AreaEntity>, timestampMillis: Long) {
        clearAreas()
        insertAreas(areas)
        upsertCatalogoMeta(CatalogoMetaEntity("areas", timestampMillis))
    }

    // --- Catálogo de Servicios por Área ---
    @Query("SELECT * FROM siac_servicios WHERE claveArea = :claveArea ORDER BY servicio ASC")
    suspend fun getServiciosPorArea(claveArea: String): List<ServicioEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServicios(servicios: List<ServicioEntity>)

    @Query("DELETE FROM siac_servicios WHERE claveArea = :claveArea")
    suspend fun clearServiciosPorArea(claveArea: String)

    @Transaction
    suspend fun replaceServiciosPorArea(
        claveArea: String,
        servicios: List<ServicioEntity>,
        timestampMillis: Long
    ) {
        clearServiciosPorArea(claveArea)
        insertServicios(servicios)
        upsertCatalogoMeta(CatalogoMetaEntity("servicios_$claveArea", timestampMillis))
    }

    // --- Catálogo de Colonias ---
    @Query("SELECT * FROM siac_colonias ORDER BY nombre ASC")
    suspend fun getColonias(): List<ColoniaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertColonias(colonias: List<ColoniaEntity>)

    @Query("DELETE FROM siac_colonias")
    suspend fun clearColonias()

    @Transaction
    suspend fun replaceColonias(colonias: List<ColoniaEntity>, timestampMillis: Long) {
        clearColonias()
        insertColonias(colonias)
        upsertCatalogoMeta(CatalogoMetaEntity("colonias", timestampMillis))
    }

    // --- Metadatos de caché ---
    @Query("SELECT actualizadoEnMillis FROM siac_catalogo_meta WHERE catalogoKey = :catalogoKey")
    suspend fun getCatalogoTimestamp(catalogoKey: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCatalogoMeta(meta: CatalogoMetaEntity)

    // --- Reportes Locales y Cola Offline ---
    @Query("SELECT * FROM siac_reportes_locales ORDER BY actualizadoEnMillis DESC, idLocal DESC")
    fun observeReportesLocales(): Flow<List<ReporteLocalEntity>>

    @Query("SELECT COUNT(*) FROM siac_reportes_locales WHERE pendienteEnvio = 1")
    fun observePendientesCount(): Flow<Int>

    @Query("SELECT * FROM siac_reportes_locales WHERE pendienteEnvio = 1 ORDER BY creadoEnMillis ASC")
    suspend fun getReportesPendientes(): List<ReporteLocalEntity>

    @Query("SELECT * FROM siac_reportes_locales WHERE folio IS NOT NULL AND pendienteEnvio = 0")
    suspend fun getReportesConFolio(): List<ReporteLocalEntity>

    @Query("SELECT * FROM siac_reportes_locales WHERE idLocal = :idLocal LIMIT 1")
    suspend fun getReporteById(idLocal: Long): ReporteLocalEntity?

    @Query("SELECT * FROM siac_reportes_locales WHERE folio = :folio LIMIT 1")
    suspend fun getReporteByFolio(folio: String): ReporteLocalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReporte(reporte: ReporteLocalEntity): Long

    @Update
    suspend fun updateReporte(reporte: ReporteLocalEntity)

    // --- Perfil Ciudadano ---
    @Query("SELECT * FROM ciudadano_perfil WHERE id = 1 LIMIT 1")
    fun observePerfilCiudadano(): Flow<CiudadanoEntity?>

    @Query("SELECT * FROM ciudadano_perfil WHERE id = 1 LIMIT 1")
    suspend fun getPerfilCiudadano(): CiudadanoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPerfilCiudadano(perfil: CiudadanoEntity)

    @Query("DELETE FROM ciudadano_perfil")
    suspend fun clearPerfilCiudadano()
}
