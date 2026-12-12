package com.example.appreporte.data.repository

import android.content.Context
import com.example.appreporte.data.local.AppReporteDatabase
import com.example.appreporte.data.remote.SiacSoapClient

/**
 * Capa de SIAC conectada al WebService real:
 * `http://td.celaya.biz:9095/WebService.asmx` (namespace `http://siacApp.gob/`).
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
            val dao = AppReporteDatabase
                .getInstance(context.applicationContext)
                .siacDao()
            return SoapSiacRepository(
                SiacRepositoryImpl(
                    dao = dao,
                    soapClient = soapClient
                )
            )
        }
    }
}
