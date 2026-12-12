package com.example.appreporte.ui.screens

import android.graphics.Paint
import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.appreporte.R
import com.example.appreporte.data.model.PerfilCiudadano
import com.example.appreporte.data.repository.SiacRepositoryImpl
import com.example.appreporte.ui.navigation.AppNavigator
import com.example.appreporte.ui.util.AdminSesion
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

class PerfilFragment : Fragment() {

    private val repositorio by lazy { SiacRepositoryImpl.getInstance(requireContext()) }
    private val adminSesion by lazy { AdminSesion(requireContext()) }

    private var modoEdicion: Boolean = false
    private var pestanaActual: Int = TAB_REGISTRO

    // Controles de la vista
    private lateinit var toolbarPerfil: MaterialToolbar
    private lateinit var tvTituloPerfil: TextView
    private lateinit var tvSubtituloPerfil: TextView
    private lateinit var cardPestanasPerfil: MaterialCardView
    private lateinit var tabLayoutPerfil: TabLayout

    private lateinit var tilNombre: TextInputLayout
    private lateinit var tietNombre: TextInputEditText
    private lateinit var tilApellidos: TextInputLayout
    private lateinit var tietApellidos: TextInputEditText
    private lateinit var tilCorreo: TextInputLayout
    private lateinit var tietCorreo: TextInputEditText
    private lateinit var tilContrasena: TextInputLayout
    private lateinit var tietContrasena: TextInputEditText
    private lateinit var tilTelefono: TextInputLayout
    private lateinit var tietTelefono: TextInputEditText
    private lateinit var tilDireccion: TextInputLayout
    private lateinit var tietDireccion: TextInputEditText
    private lateinit var tilConfirmarContrasena: TextInputLayout
    private lateinit var tietConfirmarContrasena: TextInputEditText

    private lateinit var layoutAvisoPrivacidad: LinearLayout
    private lateinit var cbAvisoPrivacidad: CheckBox
    private lateinit var tvVerAvisoPrivacidad: TextView
    private lateinit var tvErrorPerfil: TextView
    private lateinit var btnAccionPerfil: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        modoEdicion = arguments?.getBoolean(ARG_MODO_EDICION, false) ?: false
    } // Fin del onCreate

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_perfil, container, false)
    } // Fin del onCreateView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Referencias a los controles
        toolbarPerfil = view.findViewById(R.id.toolbarPerfil)
        tvTituloPerfil = view.findViewById(R.id.tvTituloPerfil)
        tvSubtituloPerfil = view.findViewById(R.id.tvSubtituloPerfil)
        cardPestanasPerfil = view.findViewById(R.id.cardPestanasPerfil)
        tabLayoutPerfil = view.findViewById(R.id.tabLayoutPerfil)

        tilNombre = view.findViewById(R.id.tilNombre)
        tietNombre = view.findViewById(R.id.tietNombre)
        tilApellidos = view.findViewById(R.id.tilApellidos)
        tietApellidos = view.findViewById(R.id.tietApellidos)
        tilCorreo = view.findViewById(R.id.tilCorreo)
        tietCorreo = view.findViewById(R.id.tietCorreo)
        tilContrasena = view.findViewById(R.id.tilContrasena)
        tietContrasena = view.findViewById(R.id.tietContrasena)
        tilTelefono = view.findViewById(R.id.tilTelefono)
        tietTelefono = view.findViewById(R.id.tietTelefono)
        tilDireccion = view.findViewById(R.id.tilDireccion)
        tietDireccion = view.findViewById(R.id.tietDireccion)
        tilConfirmarContrasena = view.findViewById(R.id.tilConfirmarContrasena)
        tietConfirmarContrasena = view.findViewById(R.id.tietConfirmarContrasena)

        layoutAvisoPrivacidad = view.findViewById(R.id.layoutAvisoPrivacidad)
        cbAvisoPrivacidad = view.findViewById(R.id.cbAvisoPrivacidad)
        tvVerAvisoPrivacidad = view.findViewById(R.id.tvVerAvisoPrivacidad)
        tvErrorPerfil = view.findViewById(R.id.tvErrorPerfil)
        btnAccionPerfil = view.findViewById(R.id.btnAccionPerfil)

        tvVerAvisoPrivacidad.paintFlags =
            tvVerAvisoPrivacidad.paintFlags or Paint.UNDERLINE_TEXT_FLAG

        // Evento clic de regreso en la barra superior
        toolbarPerfil.setNavigationOnClickListener {
            (activity as? AppNavigator)?.regresar()
        }

        // Evento clic para consultar el Aviso de Privacidad
        tvVerAvisoPrivacidad.setOnClickListener {
            mostrarDialogoAvisoPrivacidad()
        }

        // Cambio entre pestañas Registro / Iniciar sesión
        tabLayoutPerfil.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                pestanaActual = tab?.position ?: TAB_REGISTRO
                limpiarErrores()
                actualizaModoFormulario()
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        // Evento clic del botón principal (Registrar / Entrar / Guardar)
        btnAccionPerfil.setOnClickListener {
            procesarFormulario()
        }

        if (modoEdicion) {
            configurarModoEdicion()
        } else {
            val yaTieneCuenta = adminSesion.tieneCuentaRegistrada()
            pestanaActual = if (yaTieneCuenta) TAB_LOGIN else TAB_REGISTRO
            tabLayoutPerfil.getTabAt(pestanaActual)?.select()
            if (yaTieneCuenta) {
                tietCorreo.setText(adminSesion.obtenerCorreoRegistrado())
            }
            actualizaModoFormulario()
        }
    } // Fin del onViewCreated

    private fun configurarModoEdicion() {
        toolbarPerfil.visibility = View.VISIBLE
        cardPestanasPerfil.visibility = View.GONE
        tvTituloPerfil.setText(R.string.titulo_editar_perfil)
        tvSubtituloPerfil.setText(R.string.subtitulo_editar_perfil)

        tilNombre.visibility = View.VISIBLE
        tilApellidos.visibility = View.VISIBLE
        tilCorreo.visibility = View.VISIBLE
        tilTelefono.visibility = View.VISIBLE
        tilDireccion.visibility = View.VISIBLE
        tilContrasena.visibility = View.GONE
        tilConfirmarContrasena.visibility = View.GONE
        layoutAvisoPrivacidad.visibility = View.GONE
        btnAccionPerfil.setText(R.string.btn_guardar_perfil)

        viewLifecycleOwner.lifecycleScope.launch {
            val perfilActual = repositorio.obtenerPerfilCiudadano()
            if (perfilActual != null && isAdded && view != null) {
                tietNombre.setText(perfilActual.nombre)
                tietApellidos.setText(perfilActual.apellidos)
                tietCorreo.setText(perfilActual.correo)
                tietTelefono.setText(perfilActual.telefono)
                tietDireccion.setText(perfilActual.direccion)
            }
        }
    } // Fin de configurarModoEdicion()

    private fun actualizaModoFormulario() {
        if (modoEdicion) return

        val esRegistro = pestanaActual == TAB_REGISTRO
        tvTituloPerfil.setText(
            if (esRegistro) R.string.titulo_registro else R.string.titulo_login
        )
        tvSubtituloPerfil.setText(
            if (esRegistro) R.string.subtitulo_registro else R.string.subtitulo_login
        )

        val visRegistro = if (esRegistro) View.VISIBLE else View.GONE
        tilNombre.visibility = visRegistro
        tilApellidos.visibility = visRegistro
        tilTelefono.visibility = visRegistro
        tilDireccion.visibility = visRegistro
        tilConfirmarContrasena.visibility = visRegistro
        layoutAvisoPrivacidad.visibility = visRegistro

        tilCorreo.visibility = View.VISIBLE
        tilContrasena.visibility = View.VISIBLE

        btnAccionPerfil.setText(
            if (esRegistro) R.string.btn_crear_cuenta else R.string.btn_entrar
        )
    } // Fin de actualizaModoFormulario()

    private fun procesarFormulario() {
        limpiarErrores()

        val nombre = tietNombre.text.toString().trim()
        val apellidos = tietApellidos.text.toString().trim()
        val correo = tietCorreo.text.toString().trim()
        val contrasena = tietContrasena.text.toString()
        val confirmar = tietConfirmarContrasena.text.toString()
        val telefono = tietTelefono.text.toString().trim()
        val direccion = tietDireccion.text.toString().trim()

        if (modoEdicion) {
            if (nombre.isEmpty()) {
                tietNombre.setError("Error falta ingresar tu nombre")
                tietNombre.requestFocus()
                return
            }
            if (apellidos.isEmpty()) {
                tietApellidos.setError("Error falta ingresar tus apellidos")
                tietApellidos.requestFocus()
                return
            }
            if (!esCorreoValido(correo)) {
                tietCorreo.setError("Ingresa un correo electrónico válido")
                tietCorreo.requestFocus()
                return
            }
            if (direccion.isEmpty()) {
                tietDireccion.setError("Ingresa tu dirección para registrar reportes en SIAC")
                tietDireccion.requestFocus()
                return
            }

            viewLifecycleOwner.lifecycleScope.launch {
                repositorio.guardarPerfilCiudadano(
                    PerfilCiudadano(
                        nombre = nombre,
                        apellidos = apellidos,
                        correo = correo,
                        telefono = telefono,
                        direccion = direccion
                    )
                )
                adminSesion.actualizarCorreoSiCambio(correo)
                Toast.makeText(requireContext(), "Perfil actualizado", Toast.LENGTH_SHORT).show()
                (activity as? AppNavigator)?.regresar()
            }
            return
        }

        if (pestanaActual == TAB_REGISTRO) {
            // Validar que las cajas no estén vacías
            if (nombre.isEmpty()) {
                tietNombre.setError("Error falta ingresar tu nombre")
                tietNombre.requestFocus()
                return
            }
            if (apellidos.isEmpty()) {
                tietApellidos.setError("Error falta ingresar tus apellidos")
                tietApellidos.requestFocus()
                return
            }
            if (!esCorreoValido(correo)) {
                tietCorreo.setError("Ingresa un correo electrónico válido")
                tietCorreo.requestFocus()
                return
            }
            if (contrasena.length < 6) {
                tietContrasena.setError("La contraseña debe tener al menos 6 caracteres")
                tietContrasena.requestFocus()
                return
            }
            if (contrasena != confirmar) {
                tietConfirmarContrasena.setError("Las contraseñas no coinciden")
                tietConfirmarContrasena.requestFocus()
                mostrarMensajeError("Las contraseñas no coinciden.")
                return
            }
            if (direccion.isEmpty()) {
                tietDireccion.setError("Ingresa tu dirección para registrar reportes en SIAC")
                tietDireccion.requestFocus()
                return
            }
            if (!cbAvisoPrivacidad.isChecked) {
                mostrarMensajeError("Debes aceptar el Aviso de Privacidad para continuar.")
                return
            }

            viewLifecycleOwner.lifecycleScope.launch {
                repositorio.guardarPerfilCiudadano(
                    PerfilCiudadano(
                        nombre = nombre,
                        apellidos = apellidos,
                        correo = correo,
                        telefono = telefono,
                        direccion = direccion
                    )
                )
                adminSesion.registrarCredenciales(correo, contrasena)
                Toast.makeText(requireContext(), "Bienvenido: $nombre", Toast.LENGTH_SHORT).show()
                (activity as? AppNavigator)?.abrirInicio(limpiarPila = true)
            }
        } else {
            // Validar credenciales en inicio de sesión
            if (correo.isEmpty()) {
                tietCorreo.setError("Error falta ingresar tu correo")
                tietCorreo.requestFocus()
                return
            }
            if (contrasena.isEmpty()) {
                tietContrasena.setError("Error falta ingresar la contraseña")
                tietContrasena.requestFocus()
                return
            }
            if (!adminSesion.tieneCuentaRegistrada()) {
                mostrarMensajeError("Aún no hay una cuenta registrada en este dispositivo. Cambia a la pestaña Registro.")
                return
            }
            if (adminSesion.validarLogin(correo, contrasena)) {
                Toast.makeText(requireContext(), "Bienvenido", Toast.LENGTH_SHORT).show()
                (activity as? AppNavigator)?.abrirInicio(limpiarPila = true)
            } else {
                tietContrasena.setError("Verifica tus credenciales")
                tietContrasena.requestFocus()
                mostrarMensajeError("Correo o contraseña incorrectos.")
            }
        }
    } // Fin de procesarFormulario()

    private fun mostrarDialogoAvisoPrivacidad() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.aviso_privacidad_titulo)
            .setMessage(R.string.aviso_privacidad_texto)
            .setPositiveButton("Aceptar") { dialog, _ ->
                cbAvisoPrivacidad.isChecked = true
                limpiarErrores()
                dialog.dismiss()
            }
            .setNegativeButton("Cerrar") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    } // Fin de mostrarDialogoAvisoPrivacidad()

    private fun esCorreoValido(correo: String): Boolean {
        return correo.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(correo).matches()
    } // Fin de esCorreoValido()

    private fun mostrarMensajeError(mensaje: String) {
        tvErrorPerfil.text = mensaje
        tvErrorPerfil.visibility = View.VISIBLE
    } // Fin de mostrarMensajeError()

    private fun limpiarErrores() {
        tvErrorPerfil.visibility = View.GONE
        tietNombre.error = null
        tietApellidos.error = null
        tietCorreo.error = null
        tietContrasena.error = null
        tietDireccion.error = null
        tietConfirmarContrasena.error = null
    } // Fin de limpiarErrores()

    companion object {
        private const val ARG_MODO_EDICION = "arg_modo_edicion"
        private const val TAB_REGISTRO = 0
        private const val TAB_LOGIN = 1

        fun nuevaInstancia(modoEdicion: Boolean = false): PerfilFragment {
            return PerfilFragment().apply {
                arguments = bundleOf(ARG_MODO_EDICION to modoEdicion)
            }
        }
    }
} // Fin de la clase
