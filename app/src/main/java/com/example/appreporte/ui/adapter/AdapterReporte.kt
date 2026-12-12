package com.example.appreporte.ui.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.appreporte.R
import com.example.appreporte.data.model.ReporteLocal
import com.example.appreporte.ui.util.UtilidadesUi
import com.google.android.material.card.MaterialCardView

// Adaptador del RecyclerView para mostrar las tarjetas de reportes ciudadanos
class AdapterReporte(
    private var mLista: List<ReporteLocal>,
    private val mContext: Context,
    private val clickListener: (ReporteLocal) -> Unit
) : RecyclerView.Adapter<AdapterReporte.viewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): viewHolder {
        val layoutInflater = LayoutInflater.from(mContext)
        return viewHolder(layoutInflater.inflate(R.layout.celda_prototipo_reporte, parent, false))
    }

    override fun onBindViewHolder(holder: viewHolder, position: Int) {
        holder.bind(mLista[position], mContext, clickListener)
    }

    override fun getItemCount(): Int = mLista.size

    fun setTask(lista: List<ReporteLocal>) {
        mLista = lista
        notifyDataSetChanged()
    }

    fun getTasks(): List<ReporteLocal> = mLista

    class viewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        // Referencias a los controles de celda_prototipo_reporte
        val cardReporte: MaterialCardView = itemView.findViewById(R.id.cardReporte)
        val tvFolioReporte: TextView = itemView.findViewById(R.id.tvFolioReporte)
        val cardEstatusReporte: MaterialCardView = itemView.findViewById(R.id.cardEstatusReporte)
        val ivEstatusReporte: ImageView = itemView.findViewById(R.id.ivEstatusReporte)
        val tvEstatusReporte: TextView = itemView.findViewById(R.id.tvEstatusReporte)
        val tvAreaServicioReporte: TextView = itemView.findViewById(R.id.tvAreaServicioReporte)
        val tvDescripcionReporte: TextView = itemView.findViewById(R.id.tvDescripcionReporte)
        val tvDireccionReporte: TextView = itemView.findViewById(R.id.tvDireccionReporte)
        val tvFechaReporte: TextView = itemView.findViewById(R.id.tvFechaReporte)

        fun bind(rep: ReporteLocal, context: Context, clickListener: (ReporteLocal) -> Unit) {
            tvFolioReporte.text = when {
                !rep.folio.isNullOrBlank() -> "Folio #${rep.folio}"
                rep.estado == com.example.appreporte.data.model.EstadoReporteSiac.PENDIENTE_ENRUTAR ->
                    "Pendiente de enrutar"
                else -> "Folio pendiente"
            }

            val estilo = UtilidadesUi.obtenerEstiloEstatus(rep.estado, rep.pendienteEnvio)
            tvEstatusReporte.text = estilo.etiquetaUi
            ivEstatusReporte.setImageResource(estilo.iconoRes)
            cardEstatusReporte.setCardBackgroundColor(ContextCompat.getColor(context, estilo.colorFondoRes))
            cardEstatusReporte.strokeColor = ContextCompat.getColor(context, estilo.colorAcentoRes)

            val clasificacion = listOf(rep.nombreArea.trim(), rep.nombreServicio.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" · ")
                .ifEmpty { "Reporte ciudadano SIAC" }
            tvAreaServicioReporte.text = clasificacion

            tvDescripcionReporte.text = rep.peticion.ifBlank {
                rep.observaciones.ifBlank { "Sin descripción registrada" }
            }

            val calleNum = listOf(rep.calle.trim(), rep.numero.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" ")
            val ubicacion = listOf(calleNum, rep.nombreColonia.trim())
                .filter { it.isNotEmpty() }
                .joinToString(", ")
                .ifEmpty { "Celaya, Gto." }
            tvDireccionReporte.text = ubicacion

            tvFechaReporte.text = UtilidadesUi.formatearFechaMillis(rep.creadoEnMillis)

            cardReporte.setOnClickListener { clickListener(rep) }
        }
    } // Fin de la clase viewHolder
} // Fin de la clase AdapterReporte
