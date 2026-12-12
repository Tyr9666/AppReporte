package com.example.appreporte.ui.flow

import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.appreporte.R
import com.google.android.material.snackbar.Snackbar

/**
 * Base de las pantallas del flujo. Aplica edge-to-edge y comparte el encabezado
 * guinda/rosa con botón de regreso.
 */
abstract class BaseReporteActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
    }

    protected fun aplicarInsets(root: View) {
        ViewCompat.setOnApplyWindowInsetsListener(root) { vista, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            vista.setPadding(barras.left, barras.top, barras.right, barras.bottom)
            insets
        }
    }

    protected fun configurarHeader(
        titulo: String,
        subtitulo: String? = null,
        mostrarRegresar: Boolean = true,
        onRegresar: (() -> Unit)? = null
    ) {
        val header = findViewById<View>(R.id.header) ?: return
        header.findViewById<TextView>(R.id.txtHeaderTitulo).text = titulo

        val sub = header.findViewById<TextView>(R.id.txtHeaderSubtitulo)
        if (subtitulo.isNullOrBlank()) {
            sub.visibility = View.GONE
        } else {
            sub.visibility = View.VISIBLE
            sub.text = subtitulo
        }

        val botonRegresar = header.findViewById<ImageButton>(R.id.btnHeaderBack)
        if (mostrarRegresar) {
            botonRegresar.visibility = View.VISIBLE
            botonRegresar.setOnClickListener { onRegresar?.invoke() ?: finish() }
        } else {
            botonRegresar.visibility = View.GONE
        }
    }

    protected fun toast(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
    }

    protected fun snack(mensaje: String) {
        Snackbar.make(findViewById(android.R.id.content), mensaje, Snackbar.LENGTH_LONG).show()
    }
}
