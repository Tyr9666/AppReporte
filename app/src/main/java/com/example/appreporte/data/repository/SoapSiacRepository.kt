package com.example.appreporte.data.repository

import android.content.Context
import com.example.appreporte.data.local.AppReporteDatabase
import com.example.appreporte.data.local.CatalogoRespaldo
import com.example.appreporte.data.remote.SiacSoapClient

/**
 * Capa de SIAC conectada al WebService real:
 * `https://hackaton2026.celaya.gob.mx/WebService.asmx` (namespace `http://siacApp.gob/`).
 *
 * Envuelve a [SiacRepositoryImpl] para dejar un nombre explícito de la variante
 * conectada y permitir alternar con [MockSiacRepository] desde
 * [SiacRepositoryProvider].
 */
class SoapSiacRepository private constructor(
    delegate: SiacRepositoryImpl
) : SiacRepository by delegate {

    companion object {
        fun crear(
            context: Context,
            soapClient: SiacSoapClient = SiacSoapClient()
        ): SoapSiacRepository {
            val appContext = context.applicationContext
            val dao = AppReporteDatabase
                .getInstance(appContext)
                .siacDao()
            return SoapSiacRepository(
                SiacRepositoryImpl(
                    dao = dao,
                    soapClient = soapClient,
                    catalogoRespaldo = CatalogoRespaldo(appContext)
                )
            )
        }
    }
}
