package com.example.appreporte.ui.screens

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.appreporte.R
import com.example.appreporte.data.model.ReporteLocal
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.repository.SiacRepositoryImpl
import com.example.appreporte.ui.adapter.AdapterReporte
import com.example.appreporte.ui.navigation.AppNavigator
import com.example.appreporte.ui.util.AdminSesion
import com.example.appreporte.ui.util.UtilidadesUi
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class InicioFragment : Fragment() {

    private val repositorio by lazy { SiacRepositoryImpl.getInstance(requireContext()) }
    private val adminSesion by lazy { AdminSesion(requireContext()) }

    // Controles de la vista
    private lateinit var toolbarInicio: MaterialToolbar
    private lateinit var cardBannerConexion: MaterialCardView
    private lateinit var ivIconoConexion: ImageView
    private lateinit var tvTituloConexion: TextView
    private lateinit var tvSubtituloConexion: TextView
    private lateinit var btnEnviarPendientes: Button
    private lateinit var vistaErrorInicio: View
    private lateinit var cardNuevoRegistro: MaterialCardView
    private lateinit var cardAccesoJumapa: MaterialCardView
    private lateinit var tvContadorReportes: TextView
    private lateinit var btnMisRegistros: Button
    private lateinit var btnConsultarFolio: Button
    private lateinit var tvVerTodos: TextView
    private lateinit var cardSinReportesInicio: MaterialCardView

    // Componentes del RecyclerView
    private lateinit var rvReportesRecientes: RecyclerView
    private lateinit var viewAdapter: AdapterReporte
    private lateinit var viewManager: RecyclerView.LayoutManager
    val reporteList: MutableList<ReporteLocal> = ArrayList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_inicio, container, false)
    } // Fin del onCreateView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Referencias a los controles
        toolbarInicio = view.findViewById(R.id.toolbarInicio)
        cardBannerConexion = view.findViewById(R.id.cardBannerConexion)
        ivIconoConexion = view.findViewById(R.id.ivIconoConexion)
        tvTituloConexion = view.findViewById(R.id.tvTituloConexion)
        tvSubtituloConexion = view.findViewById(R.id.tvSubtituloConexion)
        btnEnviarPendientes = view.findViewById(R.id.btnEnviarPendientes)
        vistaErrorInicio = view.findViewById(R.id.vistaErrorInicio)
        cardNuevoRegistro = view.findViewById(R.id.cardNuevoRegistro)
        cardAccesoJumapa = view.findViewById(R.id.cardAccesoJumapa)
        tvContadorReportes = view.findViewById(R.id.tvContadorReportes)
        btnMisRegistros = view.findViewById(R.id.btnMisRegistros)
        btnConsultarFolio = view.findViewById(R.id.btnConsultarFolio)
        tvVerTodos = view.findViewById(R.id.tvVerTodos)
        cardSinReportesInicio = view.findViewById(R.id.cardSinReportesInicio)

        // Configuracion del RecyclerView
        rvReportesRecientes = view.findViewById(R.id.rvReportesRecientes)
        viewManager = LinearLayoutManager(requireContext())
        viewAdapter = AdapterReporte(reporteList, requireContext()) { rep: ReporteLocal ->
            onItemClickListener(rep)
        }

        rvReportesRecientes.apply {
            setHasFixedSize(false)
            layoutManager = viewManager
            adapter = viewAdapter
        }

        // Opciones del menu de la barra superior
        toolbarInicio.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_perfil -> {
                    (activity as? AppNavigator)?.abrirPerfil(modoEdicion = true)
                    true
                }
                R.id.action_cerrar_sesion -> {
                    confirmarCerrarSesion()
                    true
                }
                else -> false
            }
        }

        // Evento clic para crear un nuevo reporte
        cardNuevoRegistro.setOnClickListener {
            (activity as? AppNavigator)?.abrirFlujoNuevoReporte()
        }

        // Evento clic para abrir el aviso de JUMAPA
        cardAccesoJumapa.setOnClickListener {
            (activity as? AppNavigator)?.abrirAvisoJumapa()
        }

        // Evento clic para abrir Mis registros
        btnMisRegistros.setOnClickListener {
            (activity as? AppNavigator)?.abrirMisReportes(tabInicial = 0)
        }

        // Evento clic para abrir Buscar folio / Historial
        btnConsultarFolio.setOnClickListener {
            (activity as? AppNavigator)?.abrirMisReportes(tabInicial = 1)
        }

        tvVerTodos.setOnClickListener {
            (activity as? AppNavigator)?.abrirMisReportes(tabInicial = 0)
        }

        // Evento clic para sincronizar pendientes
        btnEnviarPendientes.setOnClickListener {
            sincronizarReportesPendientes()
        }

        observarDatosInicio()
    } // Fin del onViewCreated

    private fun onItemClickListener(rep: ReporteLocal) {
        (activity as? AppNavigator)?.abrirDetalle(rep.idLocal)
    } // Fin del onItemClickListener

    private fun confirmarCerrarSesion() {
        AlertDialog.Builder(requireContext())
            .setTitle("Cerrar sesión")
            .setMessage("¿Deseas cerrar tu sesión actual?")
            .setPositiveButton("Sí") { _, _ ->
                adminSesion.cerrarSesion(borrarCredenciales = false)
                (activity as? AppNavigator)?.abrirPerfil(modoEdicion = false)
            }
            .setNegativeButton("No") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    } // Fin de confirmarCerrarSesion()

    private fun observarDatosInicio() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    repositorio.perfilCiudadano.collect { perfil ->
                        val saludo = if (!perfil?.nombre.isNullOrBlank()) {
                            "Hola, ${perfil!!.nombre}"
                        } else {
                            getString(R.string.inicio_subtitulo_default)
                        }
                        toolbarInicio.subtitle = saludo
                    }
                }

                launch {
                    repositorio.reportesLocales.collect { lista ->
                        tvContadorReportes.text = "${lista.size} registro(s)"
                        val recientes = lista.take(2)
                        viewAdapter.setTask(recientes)
                        val sinReportes = recientes.isEmpty()
                        cardSinReportesInicio.visibility = if (sinReportes) View.VISIBLE else View.GONE
                        rvReportesRecientes.visibility = if (sinReportes) View.GONE else View.VISIBLE
                    }
                }

                launch {
                    combine(
                        UtilidadesUi.observarConectividad(requireContext()),
                        repositorio.reportesPendientesCount
                    ) { hayRed, pendientes ->
                        hayRed to pendientes
                    }.collect { (hayRed, pendientes) ->
                        actualizarBannerConexion(hayRed, pendientes)
                    }
                }
            }
        }
    } // Fin de observarDatosInicio()

    private fun actualizarBannerConexion(hayRed: Boolean, pendientes: Int) {
        if (hayRed && pendientes == 0) {
            cardBannerConexion.visibility = View.GONE
            return
        }

        val ctx = requireContext()
        cardBannerConexion.visibility = View.VISIBLE

        if (!hayRed) {
            cardBannerConexion.setCardBackgroundColor(
                ContextCompat.getColor(ctx, R.color.status_bermellon_bg)
            )
            cardBannerConexion.strokeColor = ContextCompat.getColor(ctx, R.color.status_bermellon)
            ivIconoConexion.setImageResource(R.drawable.ic_cloud_off)
            tvTituloConexion.text = "Modo sin conexión activo"
            tvSubtituloConexion.text =
                "Puedes registrar reportes; se guardarán y enviarán al recuperar conexión."
            btnEnviarPendientes.visibility = View.GONE
        } else {
            cardBannerConexion.setCardBackgroundColor(
                ContextCompat.getColor(ctx, R.color.status_azul_bg)
            )
            cardBannerConexion.strokeColor = ContextCompat.getColor(ctx, R.color.status_azul)
            ivIconoConexion.setImageResource(R.drawable.ic_cloud_sync)
            tvTituloConexion.text = "$pendientes reporte(s) pendiente(s) de envío"
            tvSubtituloConexion.text =
                "Ya tienes conexión. Puedes sincronizar tus reportes guardados."
            btnEnviarPendientes.visibility = View.VISIBLE
        }
    } // Fin de actualizarBannerConexion()

    private fun sincronizarReportesPendientes() {
        UtilidadesUi.ocultarError(vistaErrorInicio)
        btnEnviarPendientes.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repositorio.sincronizarPendientes()) {
                is ResultadoSiac.Exito -> {
                    if (isAdded) {
                        Toast.makeText(
                            requireContext(),
                            "Se sincronizaron ${res.datos} reporte(s) con el SIAC.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                is ResultadoSiac.Error -> {
                    if (isAdded && view != null) {
                        UtilidadesUi.mostrarError(
                            vistaError = vistaErrorInicio,
                            mensaje = res.mensaje,
                            diagnostico = res.diagnostico,
                            titulo = "No se pudieron enviar los reportes pendientes",
                            alReintentar = { sincronizarReportesPendientes() }
                        )
                    }
                }
            }
            if (isAdded && view != null) {
                btnEnviarPendientes.isEnabled = true
            }
        }
    } // Fin de sincronizarReportesPendientes()
} // Fin de la clase
