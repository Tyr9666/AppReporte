package com.example.appreporte.ui.flow

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.appreporte.R
import com.example.appreporte.MainActivity
import com.example.appreporte.data.repository.JumapaDetector
import com.example.appreporte.data.repository.SiacRepository
import com.example.appreporte.data.repository.SiacRepositoryProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Paso 3 del flujo: captura de la descripción, evidencia fotográfica y datos
 * del solicitante. Las fotos se copian al almacenamiento privado de la app para
 * que estén disponibles sin conexión.
 */
class CapturaReporteActivity : BaseReporteActivity() {

    private lateinit var repositorio: SiacRepository
    private lateinit var edtPeticion: TextInputEditText
    private lateinit var edtNombre: TextInputEditText
    private lateinit var edtDomicilio: TextInputEditText
    private lateinit var edtTelefono: TextInputEditText
    private lateinit var edtMail: TextInputEditText
    private lateinit var llFotos: LinearLayout

    private var archivoFoto: File? = null
    private var uriFoto: Uri? = null

    private val borrador get() = ReporteFlowSession.borrador

    private val permisoCamara =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            if (concedido) {
                abrirCamara()
            } else {
                snack("Se necesita permiso de cámara para tomar la foto.")
            }
        }

    private val tomarFoto =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { exito ->
            val archivo = archivoFoto
            if (exito && archivo != null && archivo.exists() && archivo.length() > 0) {
                borrador.fotos.add(archivo.absolutePath)
                renderFotos()
            } else {
                archivo?.delete()
                if (exito) snack("No se guardó la foto. Intenta de nuevo.")
            }
            archivoFoto = null
            uriFoto = null
        }

    private val elegirFoto =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                lifecycleScope.launch {
                    val ruta = withContext(Dispatchers.IO) {
                        FotoReporteHelper.copiarDesdeUri(this@CapturaReporteActivity, uri)
                    }
                    if (ruta != null) {
                        borrador.fotos.add(ruta)
                        renderFotos()
                    } else {
                        snack("No se pudo agregar la imagen seleccionada.")
                    }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_captura)
        aplicarInsets(findViewById(R.id.root))
        configurarHeader(
            titulo = "Captura",
            subtitulo = "Paso 3 de 4 · Describe la incidencia y adjunta evidencia"
        )

        repositorio = SiacRepositoryProvider.obtener(this)

        edtPeticion = findViewById(R.id.edtPeticion)
        edtNombre = findViewById(R.id.edtNombre)
        edtDomicilio = findViewById(R.id.edtDomicilio)
        edtTelefono = findViewById(R.id.edtTelefono)
        edtMail = findViewById(R.id.edtMail)
        llFotos = findViewById(R.id.llFotos)

        val resumenArea = findViewById<TextView>(R.id.txtResumenArea)
        val resumenDireccion = findViewById<TextView>(R.id.txtResumenDireccion)

        val area = borrador.area
        val servicio = borrador.servicio
        resumenArea.text = listOfNotNull(area?.nombreLegible, servicio?.servicio)
            .joinToString(" · ")
            .ifBlank { "Sin clasificación seleccionada" }
        resumenDireccion.text = borrador.direccionCompleta().ifBlank { "Sin ubicación capturada" }

        if (borrador.peticion.isNotBlank()) edtPeticion.setText(borrador.peticion)
        renderFotos()

        findViewById<android.view.View>(R.id.btnTomarFoto).setOnClickListener { solicitarCamara() }
        findViewById<android.view.View>(R.id.btnGaleria).setOnClickListener {
            elegirFoto.launch("image/*")
        }
        findViewById<android.view.View>(R.id.btnContinuarCaptura).setOnClickListener {
            continuar(autoEnviar = false)
        }
        findViewById<android.view.View>(R.id.btnEnviarCaptura).setOnClickListener {
            continuar(autoEnviar = true)
        }
        findViewById<android.view.View>(R.id.btnCancelarCaptura).setOnClickListener {
            confirmarCancelacion()
        }

        cargarSolicitante()
    }

    private fun cargarSolicitante() {
        lifecycleScope.launch {
            val perfil = repositorio.obtenerPerfilCiudadano()
            val nombre = borrador.nombreSolicitante.ifBlank { perfil?.nombreCompleto.orEmpty() }
            val domicilio = borrador.domicilioSolicitante.ifBlank { perfil?.direccion.orEmpty() }
            val telefono = borrador.telefono.ifBlank { perfil?.telefono.orEmpty() }
            val mail = borrador.mail.ifBlank { perfil?.correo.orEmpty() }

            edtNombre.setText(nombre)
            edtDomicilio.setText(domicilio)
            edtTelefono.setText(telefono)
            edtMail.setText(mail)
        }
    }

    private fun renderFotos() {
        FotosRenderer.render(llFotos, borrador.fotos) { ruta ->
            borrador.fotos.remove(ruta)
            renderFotos()
        }
    }

    private fun solicitarCamara() {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            abrirCamara()
        } else {
            permisoCamara.launch(Manifest.permission.CAMERA)
        }
    }

    private fun abrirCamara() {
        try {
            val (archivo, uri) = FotoReporteHelper.crearArchivoTemporal(this)
            archivoFoto = archivo
            uriFoto = uri
            tomarFoto.launch(uri)
        } catch (_: Exception) {
            snack("No se pudo abrir la cámara en este dispositivo.")
            archivoFoto?.delete()
            archivoFoto = null
            uriFoto = null
        }
    }

    private fun continuar(autoEnviar: Boolean) {
        val peticion = edtPeticion.text?.toString()?.trim().orEmpty()
        if (peticion.isBlank()) {
            snack("Describe la incidencia. Es un dato obligatorio.")
            edtPeticion.requestFocus()
            return
        }

        val area = borrador.area
        if (area != null && JumapaDetector.esAreaJumapa(area.nombreLegible)) {
            mostrarAvisoJumapa()
            return
        }
        if (repositorio.esIncidenciaJumapa(peticion)) {
            mostrarAvisoJumapa()
            return
        }

        borrador.peticion = peticion
        borrador.nombreSolicitante = edtNombre.text?.toString()?.trim().orEmpty()
        borrador.domicilioSolicitante = edtDomicilio.text?.toString()?.trim().orEmpty()
        borrador.telefono = edtTelefono.text?.toString()?.trim().orEmpty()
        borrador.mail = edtMail.text?.toString()?.trim().orEmpty()

        startActivity(
            Intent(this, ClasificacionReporteActivity::class.java)
                .putExtra(ClasificacionReporteActivity.EXTRA_ENVIAR_DIRECTO, autoEnviar)
        )
    }

    private fun mostrarAvisoJumapa() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Este reporte corresponde a JUMAPA")
            .setMessage(
                "Los problemas de agua potable, fugas, medidores y drenaje se atienden " +
                    "en la ventanilla virtual de JUMAPA. No se registrarán como reporte SIAC."
            )
            .setPositiveButton("Ir al portal") { _, _ -> abrirJumapa() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun abrirJumapa() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repositorio.jumapaPortalUrl)))
        } catch (_: Exception) {
            snack("No se encontró una aplicación para abrir el portal de JUMAPA.")
        }
    }

    private fun confirmarCancelacion() {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Cancelar el reporte?")
            .setMessage("Se descartarán los datos y las fotos capturadas hasta ahora.")
            .setPositiveButton("Sí, cancelar") { _, _ ->
                ReporteFlowSession.limpiar()
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
                finish()
            }
            .setNegativeButton("Seguir capturando", null)
            .show()
    }
}
