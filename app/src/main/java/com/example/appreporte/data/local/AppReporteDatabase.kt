package com.example.appreporte.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AreaEntity::class,
        ServicioEntity::class,
        ColoniaEntity::class,
        CatalogoMetaEntity::class,
        ReporteLocalEntity::class,
        CiudadanoEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppReporteDatabase : RoomDatabase() {

    abstract fun siacDao(): SiacDao

    companion object {
        @Volatile
        private var INSTANCE: AppReporteDatabase? = null

        fun getInstance(context: Context): AppReporteDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppReporteDatabase::class.java,
                    "app_reporte_siac.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
