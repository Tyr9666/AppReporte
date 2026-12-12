package com.example.appreporte.ui.flow

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.appreporte.R
import com.example.appreporte.data.model.ColoniaSiac
import com.example.appreporte.data.model.ResultadoSiac
import com.example.appreporte.data.repository.SiacRepository
import com.example.appreporte.data.repository.SiacRepositoryProvider
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale

/**
 * Paso 2 del flujo: ubicación del reporte.
 *
 * Muestra un mapa de Google Maps (si existe una API key válida), obtiene la
 * posición con GPS, la traduce a una dirección con Geocoder y empareja la
 * colonia detectada contra el catálogo oficial de SIAC. También permite
 * capturar la dirección manualmente y elegir la colonia de la lista.
 */
class UbicacionReporteActivity : BaseReporteActivity() {

    private lateinit var repositorio: SiacRepository
    private var mapFragment: SupportMapFragment? = null
    private lateinit var txtMapaAviso: TextView
    private lateinit var txtGpsEstado: TextView
    private lateinit var actvColonia: MaterialAutoCompleteTextView
    private lateinit var edtCalle: TextInputEditText
    private lateinit var edtNumero: TextInputEditText
    private lateinit var edtEntre1: TextInputEditText
    private lateinit var edtEntre2: TextInputEditText

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var googleMap: GoogleMap? = null
    private var marcador: Marker? = null

    private var colonias: List<ColoniaSiac> = emptyList()
    private var coloniaSeleccionada: ColoniaSiac? = null
    private var avisoRespaldoMostrado = false

    private val borrador get() = ReporteFlowSession.borrador

    private val permisoUbicacion =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permisos ->
            if (permisos.values.any { it }) {
                obtenerUbicacionActual()
            } else {
                snack("Sin permiso de ubicación puedes capturar la dirección manualmente.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ubicacion)
        aplicarInsets(findViewById(R.id.root))
        configurarHeader(
            titulo = "Ubicación",
            subtitulo = "Paso 2 de 4 · Indica dónde ocurre la incidencia"
        )

        repositorio = SiacRepositoryProvider.obtener(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        txtMapaAviso = findViewById(R.id.txtMapaAviso)
        txtGpsEstado = findViewById(R.id.txtGpsEstado)
        actvColonia = findViewById(R.id.actvColonia)
        edtCalle = findViewById(R.id.edtCalle)
        edtNumero = findViewById(R.id.edtNumero)
        edtEntre1 = findViewById(R.id.edtEntre1)
        edtEntre2 = findViewById(R.id.edtEntre2)

        findViewById<View>(R.id.btnUbicacionActual).setOnClickListener { solicitarUbicacion() }
        findViewById<View>(R.id.btnContinuarUbicacion).setOnClickListener { continuar() }

        restaurarBorrador()
        configurarMapa()
        cargarColonias()
    }

    private fun restaurarBorrador() {
        if (borrador.colonia != null) {
            coloniaSeleccionada = borrador.colonia
            actvColonia.setText(borrador.colonia?.nombre.orEmpty(), false)
        }
        if (borrador.calle.isNotBlank()) edtCalle.setText(borrador.calle)
        if (borrador.numero.isNotBlank()) edtNumero.setText(borrador.numero)
        if (borrador.entrecalle1.isNotBlank()) edtEntre1.setText(borrador.entrecalle1)
        if (borrador.entrecalle2.isNotBlank()) edtEntre2.setText(borrador.entrecalle2)
    }

    private fun configurarMapa() {
        val apiKey = getString(R.string.api_key)
        val mapaDisponible = apiKey.isNotBlank() && apiKey != "TU_API_KEY_AQUI"

        if (!mapaDisponible) {
            mostrarAvisoMapa()
            return
        }

        try {
            MapsInitializer.initialize(this)
            val fragmento = supportFragmentManager.findFragmentByTag(TAG_MAPA) as? SupportMapFragment
                ?: SupportMapFragment.newInstance().also { nuevo ->
                    supportFragmentManager.beginTransaction()
                        .replace(R.id.mapaContenedor, nuevo, TAG_MAPA)
                        .commitNow()
                }
            mapFragment = fragmento
            fragmento.getMapAsync { map -> configurarGoogleMap(map) }
        } catch (_: Exception) {
            mostrarAvisoMapa()
        }
    }

    private fun mostrarAvisoMapa() {
        findViewById<View>(R.id.mapaContenedor).visibility = View.GONE
        txtMapaAviso.visibility = View.VISIBLE
    }

    private fun configurarGoogleMap(map: GoogleMap) {
        googleMap = map
        map.uiSettings.isZoomControlsEnabled = true
        map.uiSettings.isMyLocationButtonEnabled = false
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(CELAYA, 14f))
        map.setOnMapClickListener { latLng ->
            aplicarUbicacion(latLng.latitude, latLng.longitude, geocodificar = true)
        }

        val lat = borrador.latitud
        val lng = borrador.longitud
        if (lat != null && lng != null) {
            aplicarUbicacion(lat, lng, geocodificar = false)
        }
    }

    private fun cargarColonias() {
        lifecycleScope.launch {
            when (val resultado = repositorio.obtenerColonias()) {
                is ResultadoSiac.Exito -> {
                    colonias = resultado.datos
                    actvColonia.setAdapter(
                        ArrayAdapter(
                            this@UbicacionReporteActivity,
                            android.R.layout.simple_list_item_1,
                            colonias.map { it.nombre }
                        )
                    )
                    actvColonia.setOnItemClickListener { _, _, posicion, _ ->
                        colonias.getOrNull(posicion)?.let { colonia ->
                            coloniaSeleccionada = colonia
                            actvColonia.setText(colonia.nombre, false)
                        }
                    }
                    if (resultado.desdeCache &&
                        resultado.diagnostico?.exitoso == false &&
                        !avisoRespaldoMostrado
                    ) {
                        avisoRespaldoMostrado = true
                        snack("Sin conexión con el municipio: usando catálogo guardado")
                    }
                }
                is ResultadoSiac.Error -> {
                    snack("No se pudo cargar el catálogo de colonias: ${resultado.mensaje}")
                }
            }
        }
    }

    private fun solicitarUbicacion() {
        if (!tienePermisoUbicacion()) {
            permisoUbicacion.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }
        obtenerUbicacionActual()
    }

    private fun tienePermisoUbicacion(): Boolean {
        val fina = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val gruesa = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fina || gruesa
    }

    @SuppressLint("MissingPermission")
    private fun obtenerUbicacionActual() {
        txtGpsEstado.text = "Buscando tu ubicación…"
        val cancelacion = CancellationTokenSource()
        try {
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cancelacion.token
            )
                .addOnSuccessListener { ubicacion ->
                    if (ubicacion != null) {
                        aplicarUbicacion(ubicacion.latitude, ubicacion.longitude, true)
                    } else {
                        usarUltimaUbicacion()
                    }
                }
                .addOnFailureListener { usarUltimaUbicacion() }
        } catch (_: SecurityException) {
            snack("No se pudo acceder al GPS. Captura la dirección manualmente.")
        }
    }

    @SuppressLint("MissingPermission")
    private fun usarUltimaUbicacion() {
        try {
            fusedLocationClient.lastLocation
                .addOnSuccessListener { ubicacion ->
                    if (ubicacion != null) {
                        aplicarUbicacion(ubicacion.latitude, ubicacion.longitude, true)
                    } else {
                        txtGpsEstado.text = "No se detectó ubicación. Captura la dirección manualmente."
                    }
                }
                .addOnFailureListener {
                    txtGpsEstado.text = "No se detectó ubicación. Captura la dirección manualmente."
                }
        } catch (_: SecurityException) {
            txtGpsEstado.text = "No se detectó ubicación. Captura la dirección manualmente."
        }
    }

    private fun aplicarUbicacion(latitud: Double, longitud: Double, geocodificar: Boolean) {
        borrador.latitud = latitud
        borrador.longitud = longitud

        val punto = LatLng(latitud, longitud)
        googleMap?.let { map ->
            marcador?.remove()
            marcador = map.addMarker(
                MarkerOptions()
                    .position(punto)
                    .title("Ubicación del reporte")
            )
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(punto, 17f))
        }

        txtGpsEstado.text = String.format(
            Locale.US,
            "Ubicación detectada: %.5f, %.5f",
            latitud,
            longitud
        )

        if (geocodificar) {
            geocodificar(latitud, longitud)
        }
    }

    private fun geocodificar(latitud: Double, longitud: Double) {
        lifecycleScope.launch {
            val direccion = withContext(Dispatchers.IO) {
                try {
                    val geocoder = Geocoder(
                        this@UbicacionReporteActivity,
                        Locale.forLanguageTag("es-MX")
                    )
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitud, longitud, 1)?.firstOrNull()
                } catch (_: IOException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
            }

            if (direccion == null) {
                snack("No se pudo traducir la ubicación; puedes escribir la dirección.")
                return@launch
            }

            val calle = direccion.thoroughfare.orEmpty()
            val numero = direccion.subThoroughfare.orEmpty()
            val nombreColonia = direccion.subLocality
                ?: direccion.locality
                ?: direccion.subAdminArea
                ?: ""

            if (calle.isNotBlank()) edtCalle.setText(calle)
            if (numero.isNotBlank()) edtNumero.setText(numero)
            if (nombreColonia.isNotBlank()) emparejarColonia(nombreColonia)
        }
    }

    private fun emparejarColonia(nombreDetectado: String) {
        lifecycleScope.launch {
            val encontrada = repositorio.buscarColoniaCercana(nombreDetectado)
            if (encontrada != null) {
                coloniaSeleccionada = encontrada
                actvColonia.setText(encontrada.nombre, false)
                txtGpsEstado.text = "Colonia emparejada con el catálogo: ${encontrada.nombre}"
            } else {
                actvColonia.setText(nombreDetectado, false)
                txtGpsEstado.text =
                    "Colonia detectada: $nombreDetectado (selecciona una del catálogo)."
            }
        }
    }

    private fun continuar() {
        lifecycleScope.launch {
            val textoColonia = actvColonia.text?.toString()?.trim().orEmpty()
            if (textoColonia.isBlank()) {
                snack("Selecciona la colonia.")
                return@launch
            }

            val colonia = coloniaSeleccionada?.takeIf {
                it.nombre.equals(textoColonia, ignoreCase = true)
            } ?: repositorio.buscarColoniaCercana(textoColonia)

            if (colonia == null) {
                snack("La colonia no está en el catálogo SIAC. Elige una de la lista.")
                return@launch
            }
            coloniaSeleccionada = colonia
            actvColonia.setText(colonia.nombre, false)

            val calle = edtCalle.text?.toString()?.trim().orEmpty()
            val numero = edtNumero.text?.toString()?.trim().orEmpty()
            val entre1 = edtEntre1.text?.toString()?.trim().orEmpty()
            val entre2 = edtEntre2.text?.toString()?.trim().orEmpty()

            if (calle.isBlank()) {
                snack("Ingresa la calle.")
                return@launch
            }
            if (numero.isBlank()) {
                snack("Ingresa el número (puedes usar S/N).")
                return@launch
            }
            if (entre1.isBlank() || entre2.isBlank()) {
                snack("Ingresa las dos entre calles.")
                return@launch
            }

            borrador.colonia = colonia
            borrador.calle = calle
            borrador.numero = numero
            borrador.entrecalle1 = entre1
            borrador.entrecalle2 = entre2

            startActivity(Intent(this@UbicacionReporteActivity, CapturaReporteActivity::class.java))
        }
    }

    private companion object {
        val CELAYA = LatLng(20.5236, -100.8156)
        const val TAG_MAPA = "mapa_ubicacion"
    }
}
