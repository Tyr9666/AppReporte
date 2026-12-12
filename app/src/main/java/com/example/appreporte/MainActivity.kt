package com.example.appreporte

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import com.example.appreporte.data.remote.ClasificadorApi
import com.example.appreporte.ui.flow.ReporteFlowSession
import com.example.appreporte.ui.flow.UbicacionReporteActivity
import com.example.appreporte.ui.navigation.AppNavigator
import com.example.appreporte.ui.screens.AvisoJumapaFragment
import com.example.appreporte.ui.screens.DetalleIncidenciaFragment
import com.example.appreporte.ui.screens.InicioFragment
import com.example.appreporte.ui.screens.MisReportesFragment
import com.example.appreporte.ui.screens.PerfilFragment
import com.example.appreporte.ui.util.AdminSesion

class MainActivity : AppCompatActivity(), AppNavigator {

    private lateinit var adminSesion: AdminSesion

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        adminSesion = AdminSesion(this)

        // Verificar sesion activa al iniciar la aplicacion
        if (savedInstanceState == null) {
            val fragmentoInicial: Fragment = if (adminSesion.haySesionActiva()) {
                InicioFragment()
            } else {
                PerfilFragment.nuevaInstancia(modoEdicion = false)
            }
            supportFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, fragmentoInicial)
                .commit()
        }
    } // Fin del onCreate

    override fun abrirPerfil(modoEdicion: Boolean) {
        if (modoEdicion) {
            cambiarFragmento(PerfilFragment.nuevaInstancia(modoEdicion = true), agregarAPila = true)
        } else {
            supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
            cambiarFragmento(PerfilFragment.nuevaInstancia(modoEdicion = false), agregarAPila = false)
        }
    } // Fin de abrirPerfil()

    override fun abrirInicio(limpiarPila: Boolean) {
        if (limpiarPila) {
            supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
            cambiarFragmento(InicioFragment(), agregarAPila = false)
        } else {
            cambiarFragmento(InicioFragment(), agregarAPila = true)
        }
    } // Fin de abrirInicio()

    override fun abrirFlujoNuevoReporte() {
        // El flujo real del Modulo C vive en Activities propias (Ubicacion -> Captura ->
        // Clasificacion -> Folio). Se inicia limpio para no arrastrar un borrador previo.
        ReporteFlowSession.limpiar()
        ClasificadorApi.despertar()
        startActivity(Intent(this, UbicacionReporteActivity::class.java))
    } // Fin de abrirFlujoNuevoReporte()

    override fun abrirMisReportes(tabInicial: Int) {
        cambiarFragmento(MisReportesFragment.nuevaInstancia(tabInicial), agregarAPila = true)
    } // Fin de abrirMisReportes()

    override fun abrirDetalle(idLocal: Long) {
        cambiarFragmento(DetalleIncidenciaFragment.nuevaInstancia(idLocal), agregarAPila = true)
    } // Fin de abrirDetalle()

    override fun abrirAvisoJumapa() {
        cambiarFragmento(AvisoJumapaFragment(), agregarAPila = true)
    } // Fin de abrirAvisoJumapa()

    override fun regresar() {
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStack()
        } else {
            onBackPressedDispatcher.onBackPressed()
        }
    } // Fin de regresar()

    private fun cambiarFragmento(fragmento: Fragment, agregarAPila: Boolean) {
        val transaccion = supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.fade_in,
                android.R.anim.fade_out,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
            .replace(R.id.contenedorFragmentos, fragmento)

        if (agregarAPila) {
            transaccion.addToBackStack(fragmento::class.java.simpleName)
        }
        transaccion.commit()
    } // Fin de cambiarFragmento()
} // Fin de la clase
