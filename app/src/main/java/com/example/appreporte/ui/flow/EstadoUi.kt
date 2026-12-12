package com.example.appreporte.ui.flow

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.appreporte.R
import com.example.appreporte.data.model.EstadoReporteSiac

/**
 * Colores, chips y línea del tiempo para los estados oficiales de SIAC y el
 * estado local "Pendiente de envío".
 */
object EstadoUi {

    private data class Paso(
        val estado: EstadoReporteSiac,
        val titulo: String,
        val descripcion: String
    )

    private val pasos = listOf(
        Paso(EstadoReporteSiac.PENDIENTE_ENVIO, "Pendiente de envío", "Guardado en el dispositivo"),
        Paso(EstadoReporteSiac.NUEVO, "Nuevo", "Folio registrado en SIAC"),
        Paso(EstadoReporteSiac.EN_PROCESO, "En proceso", "La dependencia atiende el reporte"),
        Paso(EstadoReporteSiac.TERMINADO, "Terminado", "Incidencia atendida"),
        Paso(EstadoReporteSiac.NO_PROCEDE, "No procede", "El reporte no puede atenderse")
    )

    private val ordenSecuencial = listOf(
        EstadoReporteSiac.PENDIENTE_ENVIO,
        EstadoReporteSiac.NUEVO,
        EstadoReporteSiac.EN_PROCESO,
        EstadoReporteSiac.TERMINADO
    )

    fun colorEstado(context: Context, estado: EstadoReporteSiac): Int {
        val colorRes = when (estado) {
            EstadoReporteSiac.PENDIENTE_ENVIO -> R.color.estado_ambar
            EstadoReporteSiac.NUEVO -> R.color.estado_azul
            EstadoReporteSiac.EN_PROCESO -> R.color.estado_naranja
            EstadoReporteSiac.TERMINADO -> R.color.estado_verde
            EstadoReporteSiac.NO_PROCEDE -> R.color.guinda_500
            EstadoReporteSiac.PENDIENTE_ENRUTAR -> R.color.estado_gris
            EstadoReporteSiac.DESCONOCIDO -> R.color.estado_gris
        }
        return ContextCompat.getColor(context, colorRes)
    }

    fun nombreEstado(estado: EstadoReporteSiac): String = when (estado) {
        EstadoReporteSiac.PENDIENTE_ENVIO -> "Pendiente de envío"
        EstadoReporteSiac.NUEVO -> "Nuevo"
        EstadoReporteSiac.EN_PROCESO -> "En proceso"
        EstadoReporteSiac.TERMINADO -> "Terminado"
        EstadoReporteSiac.NO_PROCEDE -> "No procede"
        EstadoReporteSiac.PENDIENTE_ENRUTAR -> EstadoReporteSiac.PENDIENTE_ENRUTAR.etiqueta
        EstadoReporteSiac.DESCONOCIDO -> "Desconocido"
    }

    fun aplicarChip(chip: TextView, estado: EstadoReporteSiac) {
        val contexto = chip.context
        chip.text = nombreEstado(estado)
        chip.setTextColor(Color.WHITE)
        chip.textSize = 12f
        chip.typeface = Typeface.DEFAULT_BOLD
        chip.gravity = Gravity.CENTER
        chip.setPadding(dp(contexto, 14), dp(contexto, 6), dp(contexto, 14), dp(contexto, 6))
        chip.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(contexto, 40).toFloat()
            setColor(colorEstado(contexto, estado))
        }
    }

    /**
     * Dibuja la línea del tiempo vertical. Los pasos alcanzados se pintan con
     * su color de estado; los futuros quedan en gris.
     */
    fun renderTimeline(contenedor: LinearLayout, estadoActual: EstadoReporteSiac) {
        contenedor.removeAllViews()
        val contexto = contenedor.context
        val indiceActual = ordenSecuencial.indexOf(estadoActual)
        val gris = ContextCompat.getColor(contexto, R.color.estado_gris_claro)

        val pasosAMostrar = if (estadoActual == EstadoReporteSiac.PENDIENTE_ENRUTAR) {
            listOf(
                Paso(
                    EstadoReporteSiac.PENDIENTE_ENRUTAR,
                    "Recibido, pendiente de enrutar",
                    "Recibimos tu reporte y lo turnaremos a la dependencia correspondiente"
                ),
                Paso(EstadoReporteSiac.NUEVO, "Turnado a dependencia", "En espera de asignación"),
                Paso(EstadoReporteSiac.EN_PROCESO, "En proceso", "La dependencia atiende el reporte"),
                Paso(EstadoReporteSiac.TERMINADO, "Terminado", "Incidencia atendida")
            )
        } else {
            pasos
        }

        pasosAMostrar.forEachIndexed { indice, paso ->
            val activo = when {
                estadoActual == EstadoReporteSiac.PENDIENTE_ENRUTAR ->
                    paso.estado == EstadoReporteSiac.PENDIENTE_ENRUTAR
                estadoActual == EstadoReporteSiac.NO_PROCEDE ->
                    paso.estado == EstadoReporteSiac.NO_PROCEDE
                indiceActual >= 0 -> {
                    val posicionPaso = ordenSecuencial.indexOf(paso.estado)
                    posicionPaso >= 0 && posicionPaso <= indiceActual
                }
                else -> false
            }
            val color = if (activo) colorEstado(contexto, paso.estado) else gris

            val fila = LinearLayout(contexto).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
            }

            val indicador = LinearLayout(contexto).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
            }

            val punto = View(contexto).apply {
                layoutParams = LinearLayout.LayoutParams(dp(contexto, 16), dp(contexto, 16))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                }
            }
            indicador.addView(punto)

            if (indice < pasosAMostrar.lastIndex) {
                val linea = View(contexto).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(contexto, 2), dp(contexto, 30))
                    setBackgroundColor(color)
                }
                indicador.addView(linea)
            }

            fila.addView(
                indicador,
                LinearLayout.LayoutParams(dp(contexto, 24), LinearLayout.LayoutParams.WRAP_CONTENT)
            )

            val textos = LinearLayout(contexto).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(contexto, 12), 0, 0, if (indice < pasosAMostrar.lastIndex) dp(contexto, 16) else 0)
            }

            val titulo = TextView(contexto).apply {
                text = paso.titulo
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(
                    if (activo) ContextCompat.getColor(contexto, R.color.texto_principal)
                    else ContextCompat.getColor(contexto, R.color.texto_secundario)
                )
            }
            val descripcion = TextView(contexto).apply {
                text = paso.descripcion
                textSize = 12f
                setTextColor(ContextCompat.getColor(contexto, R.color.texto_secundario))
            }
            textos.addView(titulo)
            textos.addView(descripcion)

            fila.addView(
                textos,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
            contenedor.addView(fila)
        }
    }

    private fun dp(context: Context, valor: Int): Int =
        (valor * context.resources.displayMetrics.density).toInt()
}
