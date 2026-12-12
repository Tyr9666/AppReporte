package com.example.appreporte.data.remote

import com.example.appreporte.data.model.Clasificacion
import com.example.appreporte.data.model.ResultadoSiac
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

/**
 * Cliente HTTP para el backend de clasificación con IA (`celaya-clasificador`).
 */
object ClasificadorApi {

    private const val BASE_URL = "https://celaya-clasificador.onrender.com"
    private const val API_KEY = ""
    private const val TIMEOUT_SEGUNDOS = 90L

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS)
        .callTimeout(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS)
        .build()

    /**
     * Despierta el servidor en segundo plano (`GET /salud`) sin bloquear ni lanzar excepciones.
     */
    fun despertar() {
        try {
            val builder = Request.Builder()
                .url("$BASE_URL/salud")
                .get()
            if (API_KEY.isNotBlank()) {
                builder.addHeader("X-API-Key", API_KEY)
            }
            client.newCall(builder.build()).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    // Se ignora deliberadamente: es solo un precalentamiento del servidor.
                }

                override fun onResponse(call: Call, response: Response) {
                    response.close()
                }
            })
        } catch (_: Exception) {
            // Falla en silencio por diseño.
        }
    }

    /**
     * Envía el texto y/o fotografía preparada al endpoint `POST /clasificar`.
     */
    suspend fun clasificar(texto: String?, foto: File?): ResultadoSiac<Clasificacion> =
        withContext(Dispatchers.IO) {
            val textoLimpio = texto?.trim()?.takeIf { it.isNotEmpty() }
            val fotoValida = foto?.takeIf { it.exists() && it.length() > 0L }

            if (textoLimpio == null && fotoValida == null) {
                return@withContext ResultadoSiac.Error("Escribe una descripción o toma una foto")
            }

            val multipartBuilder = MultipartBody.Builder().setType(MultipartBody.FORM)
            if (textoLimpio != null) {
                multipartBuilder.addFormDataPart("texto", textoLimpio)
            }
            if (fotoValida != null) {
                val mediaType = "image/jpeg".toMediaType()
                multipartBuilder.addFormDataPart(
                    name = "foto",
                    filename = "foto.jpg",
                    body = fotoValida.asRequestBody(mediaType)
                )
            }

            val requestBuilder = Request.Builder()
                .url("$BASE_URL/clasificar")
                .post(multipartBuilder.build())
            if (API_KEY.isNotBlank()) {
                requestBuilder.addHeader("X-API-Key", API_KEY)
            }

            try {
                client.newCall(requestBuilder.build()).execute().use { response ->
                    val bodyText = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val mensajeUsuario = when (response.code) {
                            400 -> "Escribe una descripción o toma una foto"
                            413 -> "La foto pesa demasiado, intenta de nuevo"
                            415 -> "Formato de imagen no permitido"
                            else -> "No pudimos clasificar tu reporte en este momento. Puedes elegir la categoría manualmente"
                        }
                        return@withContext ResultadoSiac.Error(mensajeUsuario)
                    }

                    val json = JSONObject(bodyText)
                    val clasificacion = Clasificacion(
                        tipo = json.optString("tipo", "otro").ifBlank { "otro" },
                        claveArea = if (json.isNull("claveArea")) null else json.optInt("claveArea"),
                        claveServicio = if (json.isNull("claveServicio")) null else json.optInt("claveServicio"),
                        confianza = json.optDouble("confianza", 0.0).let { if (it.isNaN()) 0.0 else it },
                        resumen = json.optString("resumen", ""),
                        esJumapa = json.optBoolean("esJumapa", false),
                        requiereRevision = json.optBoolean("requiereRevision", false),
                        destino = json.optString("destino", "revision").ifBlank { "revision" },
                        motivo = json.optString("motivo", "")
                    )
                    ResultadoSiac.Exito(clasificacion)
                }
            } catch (e: SocketTimeoutException) {
                ResultadoSiac.Error(
                    mensaje = "No hay conexión o el servidor tardó demasiado. Puedes elegir la categoría manualmente",
                    causa = e
                )
            } catch (e: InterruptedIOException) {
                ResultadoSiac.Error(
                    mensaje = "No hay conexión o el servidor tardó demasiado. Puedes elegir la categoría manualmente",
                    causa = e
                )
            } catch (e: IOException) {
                ResultadoSiac.Error(
                    mensaje = "No hay conexión o el servidor tardó demasiado. Puedes elegir la categoría manualmente",
                    causa = e
                )
            } catch (e: JSONException) {
                ResultadoSiac.Error(
                    mensaje = "No pudimos interpretar la clasificación. Puedes elegir la categoría manualmente",
                    causa = e
                )
            } catch (e: Exception) {
                ResultadoSiac.Error(
                    mensaje = "Ocurrió un problema al analizar el reporte. Puedes elegir la categoría manualmente",
                    causa = e
                )
            }
        }
}
