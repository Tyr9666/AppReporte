package com.example.appreporte.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "siac_areas")
data class AreaEntity(
    @PrimaryKey val claveArea: String,
    val nombreRaw: String,
    val nombreLegible: String
)

@Entity(
    tableName = "siac_servicios",
    primaryKeys = ["claveServicio", "claveArea"]
)
data class ServicioEntity(
    val claveServicio: String,
    val claveArea: String,
    val servicio: String,
    val descripcion: String,
    val tiempoRespuesta: String?,
    val direccion: String,
    val departamento: String
)

@Entity(tableName = "siac_colonias")
data class ColoniaEntity(
    @PrimaryKey val claveColonia: String,
    val nombre: String
)

@Entity(tableName = "siac_catalogo_meta")
data class CatalogoMetaEntity(
    @PrimaryKey val catalogoKey: String,
    val actualizadoEnMillis: Long
)

@Entity(tableName = "siac_reportes_locales")
data class ReporteLocalEntity(
    @PrimaryKey(autoGenerate = true) val idLocal: Long = 0,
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
    val estadoCodigo: Int,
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

@Entity(tableName = "ciudadano_perfil")
data class CiudadanoEntity(
    @PrimaryKey val id: Int = 1,
    val nombre: String,
    val apellidos: String,
    val correo: String,
    val telefono: String,
    val direccion: String
)
