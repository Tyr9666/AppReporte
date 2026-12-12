package com.example.appreporte.ui.screens

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.os.bundleOf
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
import com.example.appreporte.ui.util.UtilidadesUi
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MisReportesFragment : Fragment() {

    private val repositorio by lazy { SiacRepositoryImpl.getInstance(requireContext()) }

    // Controles de la vista
    private lateinit var toolbarMisReportes: MaterialToolbar
    private lateinit var tabLayoutReportes: TabLayout
    private lateinit var cardBuscadorFolio: MaterialCardView
    private lateinit var tilBuscarFolio: TextInputLayout
    private lateinit var tietBuscarFolio: TextInputEditText
    private lateinit var btnBuscarFolio: MaterialButton
    private lateinit var pbBuscandoFolio: ProgressBar
    private lateinit var vistaErrorReportes: View
    private lateinit var cardSinReportes: MaterialCardView
    private lateinit var tvSinReportesTitulo: TextView
    private lateinit var tvSinReportesDesc: TextView

    // Componentes del RecyclerView
    private lateinit var rvMisReportes: RecyclerView
    private lateinit var viewAdapter: AdapterReporte
    private lateinit var viewManager: RecyclerView.LayoutManager
    val reporteList: MutableList<ReporteLocal> = ArrayList()

    private var tabActual: Int = TAB_MIS_REGISTROS
    private var todosLosReportes: List<ReporteLocal> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tabActual = arguments?.getInt(ARG_TAB_INICIAL, TAB_MIS_REGISTROS) ?: TAB_MIS_REGISTROS
    } // Fin del onCreate

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_mis_reportes, container, false)
    } // Fin del onCreateView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Referencias a los controles
        toolbarMisReportes = view.findViewById(R.id.toolbarMisReportes)
        tabLayoutReportes = view.findViewById(R.id.tabLayoutReportes)
        cardBuscadorFolio = view.findViewById(R.id.cardBuscadorFolio)
        tilBuscarFolio = view.findViewById(R.id.tilBuscarFolio)
        tietBuscarFolio = view.findViewById(R.id.tietBuscarFolio)
        btnBuscarFolio = view.findViewById(R.id.btnBuscarFolio)
        pbBuscandoFolio = view.findViewById(R.id.pbBuscandoFolio)
        vistaErrorReportes = view.findViewById(R.id.vistaErrorReportes)
        cardSinReportes = view.findViewById(R.id.cardSinReportes)
        tvSinReportesTitulo = view.findViewById(R.id.tvSinReportesTitulo)
        tvSinReportesDesc = view.findViewById(R.id.tvSinReportesDesc)

        // Configuracion del RecyclerView
        rvMisReportes = view.findViewById(R.id.rvMisReportes)
        viewManager = LinearLayoutManager(requireContext())
        viewAdapter = AdapterReporte(reporteList, requireContext()) { rep: ReporteLocal ->
            onItemClickListener(rep)
        }

        rvMisReportes.apply {
            setHasFixedSize(false)
            layoutManager = viewManager
            adapter = viewAdapter
        }

        // Evento de regreso y menu de la barra superior
        toolbarMisReportes.setNavigationOnClickListener {
            (activity as? AppNavigator)?.regresar()
        }

        toolbarMisReportes.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_actualizar) {
                refrescarEstatusEnServidor()
                true
            } else {
                false
            }
        }

        // Pestañas Mis registros / Historial
        tabLayoutReportes.getTabAt(tabActual)?.select()
        tabLayoutReportes.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                tabActual = tab?.position ?: TAB_MIS_REGISTROS
                UtilidadesUi.ocultarError(vistaErrorReportes)
                cargaReportesSegunPestana()
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        // Evento clic del boton Buscar folio
        btnBuscarFolio.setOnClickListener {
            buscarFolioEnSiac()
        }

        tietBuscarFolio.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                buscarFolioEnSiac()
                true
            } else {
                false
            }
        }

        observarReportes()
    } // Fin del onViewCreated

    private fun onItemClickListener(rep: ReporteLocal) {
        (activity as? AppNavigator)?.abrirDetalle(rep.idLocal)
    } // Fin del onItemClickListener

    private fun observarReportes() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                repositorio.reportesLocales.collect { lista ->
                    todosLosReportes = lista
                    cargaReportesSegunPestana()
                }
            }
        }
    } // Fin de observarReportes()

    private fun cargaReportesSegunPestana() {
        val misRegistros = todosLosReportes.filter {
            it.pendienteEnvio || it.nombreArea != "Consulta SIAC"
        }
        val historial = todosLosReportes.filter { !it.folio.isNullOrBlank() }

        tabLayoutReportes.getTabAt(TAB_MIS_REGISTROS)?.text = "Mis registros (${misRegistros.size})"
        tabLayoutReportes.getTabAt(TAB_HISTORIAL)?.text = "Historial (${historial.size})"

        cardBuscadorFolio.visibility = if (tabActual == TAB_HISTORIAL) View.VISIBLE else View.GONE

        val listaVisible = if (tabActual == TAB_MIS_REGISTROS) misRegistros else historial
        viewAdapter.setTask(listaVisible)

        if (listaVisible.isEmpty()) {
            rvMisReportes.visibility = View.GONE
            cardSinReportes.visibility = View.VISIBLE
            if (tabActual == TAB_MIS_REGISTROS) {
                tvSinReportesTitulo.setText(R.string.empty_mis_registros_titulo)
                tvSinReportesDesc.setText(R.string.empty_mis_registros_desc)
            } else {
                tvSinReportesTitulo.setText(R.string.empty_historial_titulo)
                tvSinReportesDesc.setText(R.string.empty_historial_desc)
            }
        } else {
            rvMisReportes.visibility = View.VISIBLE
            cardSinReportes.visibility = View.GONE
        }
    } // Fin de cargaReportesSegunPestana()

    private fun buscarFolioEnSiac() {
        val folio = tietBuscarFolio.text.toString().filter { it.isDigit() }
        if (folio.isBlank()) {
            tietBuscarFolio.setError("Ingresa un número de folio")
            tietBuscarFolio.requestFocus()
            return
        }
        tietBuscarFolio.error = null
        tilBuscarFolio.error = null
        UtilidadesUi.ocultarError(vistaErrorReportes)

        btnBuscarFolio.isEnabled = false
        btnBuscarFolio.icon = null
        pbBuscandoFolio.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repositorio.consultarEstatusPorFolio(folio, guardarEnHistorial = true)) {
                is ResultadoSiac.Exito -> {
                    if (isAdded && view != null) {
                        tietBuscarFolio.setText("")
                    }
                    val guardado = repositorio.reportesLocales.first()
                        .firstOrNull { it.folio == folio }
                    if (guardado != null) {
                        (activity as? AppNavigator)?.abrirDetalle(guardado.idLocal)
                    } else if (isAdded) {
                        Toast.makeText(
                            requireContext(),
                            "Folio #$folio: ${res.datos.estatusTexto}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                is ResultadoSiac.Error -> {
                    if (isAdded && view != null) {
                        UtilidadesUi.mostrarError(
                            vistaError = vistaErrorReportes,
                            mensaje = res.mensaje,
                            diagnostico = res.diagnostico,
                            titulo = "No se pudo consultar el folio #$folio",
                            alReintentar = { buscarFolioEnSiac() }
                        )
                    }
                }
            }

            if (isAdded && view != null) {
                pbBuscandoFolio.visibility = View.GONE
                btnBuscarFolio.setIconResource(R.drawable.ic_search)
                btnBuscarFolio.isEnabled = true
            }
        }
    } // Fin de buscarFolioEnSiac()

    private fun refrescarEstatusEnServidor() {
        UtilidadesUi.ocultarError(vistaErrorReportes)
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repositorio.refrescarEstatusLocales()) {
                is ResultadoSiac.Exito -> {
                    if (isAdded) {
                        Toast.makeText(
                            requireContext(),
                            "Estatus actualizado (${res.datos} folio(s)).",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                is ResultadoSiac.Error -> {
                    if (isAdded && view != null) {
                        UtilidadesUi.mostrarError(
                            vistaError = vistaErrorReportes,
                            mensaje = res.mensaje,
                            diagnostico = res.diagnostico,
                            titulo = "Error al actualizar estatus desde SIAC",
                            alReintentar = { refrescarEstatusEnServidor() }
                        )
                    }
                }
            }
        }
    } // Fin de refrescarEstatusEnServidor()

    companion object {
        private const val ARG_TAB_INICIAL = "arg_tab_inicial"
        const val TAB_MIS_REGISTROS = 0
        const val TAB_HISTORIAL = 1

        fun nuevaInstancia(tabInicial: Int = TAB_MIS_REGISTROS): MisReportesFragment {
            return MisReportesFragment().apply {
                arguments = bundleOf(ARG_TAB_INICIAL to tabInicial)
            }
        }
    }
} // Fin de la clase
