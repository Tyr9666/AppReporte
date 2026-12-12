package com.example.appreporte.ui.flow

import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.appreporte.R

/**
 * Pinta la tira de miniaturas de evidencia fotográfica dentro de un
 * contenedor horizontal.
 */
object FotosRenderer {

    fun render(
        contenedor: LinearLayout,
        fotos: List<String>,
        onQuitar: ((String) -> Unit)? = null
    ) {
        contenedor.removeAllViews()
        val contexto = contenedor.context
        if (fotos.isEmpty()) {
            val vacio = TextView(contexto).apply {
                text = "Aún no hay fotos adjuntas"
                setTextColor(contexto.getColor(R.color.texto_secundario))
                textSize = 13f
                setPadding(8, 24, 8, 24)
            }
            contenedor.addView(vacio)
            return
        }

        val inflater = LayoutInflater.from(contexto)
        fotos.forEach { ruta ->
            val item = inflater.inflate(R.layout.item_foto, contenedor, false)
            val imagen = item.findViewById<ImageView>(R.id.imgFoto)
            val quitar = item.findViewById<TextView>(R.id.btnQuitarFoto)

            try {
                imagen.setImageURI(FotoReporteHelper.uriDe(ruta))
            } catch (_: Exception) {
                imagen.setImageResource(R.drawable.ic_foto_placeholder)
            }

            if (onQuitar != null) {
                quitar.visibility = View.VISIBLE
                quitar.setOnClickListener { onQuitar.invoke(ruta) }
            } else {
                quitar.visibility = View.GONE
            }
            contenedor.addView(item)
        }
    }
}
