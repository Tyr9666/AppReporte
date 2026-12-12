package com.example.appreporte.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.appreporte.R
import com.example.appreporte.ui.navigation.AppNavigator
import com.google.android.material.appbar.MaterialToolbar

class AvisoJumapaFragment : Fragment() {

    // Controles de la vista
    private lateinit var toolbarJumapa: MaterialToolbar
    private lateinit var tvUrlJumapa: TextView
    private lateinit var btnIrPortalJumapa: Button
    private lateinit var btnRegresar: Button

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_aviso_jumapa, container, false)
    } // Fin del onCreateView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Referencias a los controles
        toolbarJumapa = view.findViewById(R.id.toolbarJumapa)
        tvUrlJumapa = view.findViewById(R.id.tvUrlJumapa)
        btnIrPortalJumapa = view.findViewById(R.id.btnIrPortalJumapa)
        btnRegresar = view.findViewById(R.id.btnRegresar)

        tvUrlJumapa.setText(R.string.jumapa_app_badge)

        // Evento de regreso en toolbar y boton
        toolbarJumapa.setNavigationOnClickListener {
            (activity as? AppNavigator)?.regresar()
        }

        btnRegresar.setOnClickListener {
            (activity as? AppNavigator)?.regresar()
        }

        // Evento clic para abrir la app oficial de JUMAPA Celaya o su ficha en Google Play
        btnIrPortalJumapa.setOnClickListener {
            abrirAppOPlayStoreJumapa()
        }

        actualizarTextoBotonApp()
    } // Fin del onViewCreated

    override fun onResume() {
        super.onResume()
        actualizarTextoBotonApp()
    } // Fin del onResume

    private fun actualizarTextoBotonApp() {
        val appInstalada = requireContext().packageManager
            .getLaunchIntentForPackage(PAQUETE_APP_JUMAPA) != null
        if (appInstalada) {
            btnIrPortalJumapa.setText(R.string.btn_abrir_app_jumapa)
        } else {
            btnIrPortalJumapa.setText(R.string.btn_ir_portal_jumapa)
        }
    } // Fin de actualizarTextoBotonApp()

    private fun abrirAppOPlayStoreJumapa() {
        val ctx = requireContext()
        val intentApp = ctx.packageManager.getLaunchIntentForPackage(PAQUETE_APP_JUMAPA)
        if (intentApp != null) {
            startActivity(intentApp)
            return
        }

        // Si no esta instalada, abre la ficha oficial en Google Play Store
        try {
            val intentPlayStore = Intent(Intent.ACTION_VIEW, Uri.parse(URI_PLAY_STORE))
            startActivity(intentPlayStore)
        } catch (_: ActivityNotFoundException) {
            try {
                val intentWeb = Intent(Intent.ACTION_VIEW, Uri.parse(URL_PLAY_STORE_WEB))
                startActivity(intentWeb)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(
                    ctx,
                    "No se pudo abrir Google Play para descargar JUMAPA Celaya.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    } // Fin de abrirAppOPlayStoreJumapa()

    companion object {
        private const val PAQUETE_APP_JUMAPA = "mx.gob.jumapacelaya.jumapaepay"
        private const val URI_PLAY_STORE = "market://details?id=$PAQUETE_APP_JUMAPA"
        private const val URL_PLAY_STORE_WEB =
            "https://play.google.com/store/apps/details?id=$PAQUETE_APP_JUMAPA"
    }
} // Fin de la clase
