package com.example.appreporte.ui.util

import android.content.Context
import java.security.MessageDigest

// Administra la sesion local y las credenciales guardadas en el dispositivo
class AdminSesion(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(NOMBRE_PREFS, Context.MODE_PRIVATE)

    fun haySesionActiva(): Boolean {
        return prefs.getBoolean(CLAVE_SESION_ACTIVA, false)
    } // Fin de haySesionActiva()

    fun tieneCuentaRegistrada(): Boolean {
        return !prefs.getString(CLAVE_CORREO, null).isNullOrBlank()
    } // Fin de tieneCuentaRegistrada()

    fun obtenerCorreoRegistrado(): String {
        return prefs.getString(CLAVE_CORREO, "").orEmpty()
    } // Fin de obtenerCorreoRegistrado()

    fun registrarCredenciales(correo: String, contrasena: String) {
        prefs.edit()
            .putString(CLAVE_CORREO, correo.trim().lowercase())
            .putString(CLAVE_CONTRASENA_HASH, generarSha256(contrasena))
            .putBoolean(CLAVE_AVISO_PRIVACIDAD, true)
            .putBoolean(CLAVE_SESION_ACTIVA, true)
            .apply()
    } // Fin de registrarCredenciales()

    fun actualizarCorreoSiCambio(nuevoCorreo: String) {
        prefs.edit()
            .putString(CLAVE_CORREO, nuevoCorreo.trim().lowercase())
            .apply()
    } // Fin de actualizarCorreoSiCambio()

    fun validarLogin(correo: String, contrasena: String): Boolean {
        val correoGuardado = prefs.getString(CLAVE_CORREO, null) ?: return false
        val hashGuardado = prefs.getString(CLAVE_CONTRASENA_HASH, null) ?: return false
        val coincide = correoGuardado.equals(correo.trim(), ignoreCase = true) &&
            hashGuardado == generarSha256(contrasena)
        if (coincide) {
            prefs.edit().putBoolean(CLAVE_SESION_ACTIVA, true).apply()
        }
        return coincide
    } // Fin de validarLogin()

    // Cierra la sesion activa conservando la cuenta para volver a entrar, o borra todo si se indica
    fun cerrarSesion(borrarCredenciales: Boolean = false) {
        if (borrarCredenciales) {
            prefs.edit().clear().apply()
        } else {
            prefs.edit().putBoolean(CLAVE_SESION_ACTIVA, false).apply()
        }
    } // Fin de cerrarSesion()

    private fun generarSha256(texto: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(texto.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    } // Fin de generarSha256()

    companion object {
        private const val NOMBRE_PREFS = "app_reporte_auth_prefs"
        private const val CLAVE_CORREO = "correo_registrado"
        private const val CLAVE_CONTRASENA_HASH = "password_sha256"
        private const val CLAVE_AVISO_PRIVACIDAD = "aviso_privacidad_aceptado"
        private const val CLAVE_SESION_ACTIVA = "sesion_activa"
    }
} // Fin de la clase AdminSesion
