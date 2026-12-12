package com.example.appreporte.ui.navigation

// Interfaz de navegacion entre las 9 pantallas de la aplicacion
interface AppNavigator {
    // Pantalla 1: Perfil (Login, Registro o Editar Perfil)
    fun abrirPerfil(modoEdicion: Boolean = false)

    // Pantalla 2: Inicio
    fun abrirInicio(limpiarPila: Boolean = false)

    // Pantallas 3 a 6 (Parte C - Jav-D): Nuevo reporte
    fun abrirFlujoNuevoReporte()

    // Pantalla 7: Mis reportes (0 = Mis registros, 1 = Historial / Buscar folio)
    fun abrirMisReportes(tabInicial: Int = 0)

    // Pantalla 8: Detalle de incidencia
    fun abrirDetalle(idLocal: Long)

    // Pantalla 9: Aviso JUMAPA
    fun abrirAvisoJumapa()

    // Regresa a la pantalla anterior
    fun regresar()
} // Fin de la interfaz AppNavigator
