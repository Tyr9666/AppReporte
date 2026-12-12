package com.example.appreporte.ui.screens

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.appreporte.R
import com.example.appreporte.data.model.ReporteSiacRequest
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.repository.SiacRepositoryImpl
import com.example.appreporte.ui.navigation.AppNavigator
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.launch

// Pantalla temporal mientras se integran las Pantallas 3 a 6 de la Parte C (Jav-D)
class FlujoReportePlaceholderFragment : Fragment() {

    private val repositorio by lazy { SiacRepositoryImpl.getInstance(requireContext()) }

    // Controles de la vista
    private lateinit var toolbarNuevoReporte: MaterialToolbar
    private lateinit var btnProbarReporteOffline: Button
    private lateinit var btnProbarAvisoJumapa: Button
    private lateinit var btnVolverInicio: Button

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_flujo_reporte_placeholder, container, false)
    } // Fin del onCreateView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Referencias a los controles
        toolbarNuevoReporte = view.findViewById(R.id.toolbarNuevoReporte)
        btnProbarReporteOffline = view.findViewById(R.id.btnProbarReporteOffline)
        btnProbarAvisoJumapa = view.findViewById(R.id.btnProbarAvisoJumapa)
        btnVolverInicio = view.findViewById(R.id.btnVolverInicio)

        toolbarNuevoReporte.setNavigationOnClickListener {
            (activity as? AppNavigator)?.regresar()
        }

        btnVolverInicio.setOnClickListener {
            (activity as? AppNavigator)?.regresar()
        }

        // Prueba de canalizacion hacia Aviso JUMAPA
        btnProbarAvisoJumapa.setOnClickListener {
            val textoEjemplo = "Fuga de agua potable en la esquina"
            if (repositorio.esIncidenciaJumapa(textoEjemplo)) {
                (activity as? AppNavigator)?.abrirAvisoJumapa()
            }
        }

        // Prueba de registro para validar la pantalla de Detalle
        btnProbarReporteOffline.setOnClickListener {
            btnProbarReporteOffline.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                val perfil = repositorio.obtenerPerfilCiudadano()
                val solicitudDemo = ReporteSiacRequest(
                    claveServicio = "01",
                    claveColonia = "001",
                    calle = "Blvd. Adolfo López Mateos",
                    numero = "214",
                    entrecalle1 = "Allende",
                    entrecalle2 = "Morelos",
                    peticion = "Reporte de demostración para validar el flujo hacia Detalle de Incidencia.",
                    nombreSolicitante = perfil?.nombreCompleto?.ifBlank { "Ciudadano Demo" } ?: "Ciudadano Demo",
                    domicilioSolicitante = perfil?.direccion?.ifBlank { "Centro, Celaya" } ?: "Centro, Celaya",
                    telefono = perfil?.telefono.orEmpty(),
                    mail = perfil?.correo.orEmpty(),
                    claveArea = "01",
                    nombreArea = "Baches y Pavimento",
                    nombreServicio = "ATENCION GENERAL DEL AREA",
                    nombreColonia = "CENTRO"
                )
                when (val res = repositorio.registrarReporte(solicitudDemo, guardarOfflineSiFalla = true)) {
                    is ResultadoSiac.Exito -> {
                        (activity as? AppNavigator)?.abrirDetalle(res.datos.idLocal)
                    }
                    is ResultadoSiac.Error -> {
                        if (isAdded) {
                            Toast.makeText(requireContext(), res.mensaje, Toast.LENGTH_LONG).show()
                        }
                    }
                }
                if (isAdded && view != null) {
                    btnProbarReporteOffline.isEnabled = true
                }
            }
        }
    } // Fin del onViewCreated
} // Fin de la clase
