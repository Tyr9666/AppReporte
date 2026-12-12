package com.example.appreporte.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.appreporte.R

/**
 * Canal y avisos locales para reportes guardados o enviados.
 */
object NotificacionesReporte {

    const val CANAL_ID = "reportes_siac"
    private const val PREFS = "prefs_reportes"
    private const val CLAVE_ACTIVAS = "notificaciones_activas"

    fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val canal = NotificationChannel(
            CANAL_ID,
            "Reportes ciudadanos",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos de guardado local, envío automático y estatus de reportes"
        }
        manager.createNotificationChannel(canal)
    }

    fun estanActivas(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(CLAVE_ACTIVAS, true)
    }

    fun configurar(context: Context, activas: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CLAVE_ACTIVAS, activas)
            .apply()
    }

    fun notificar(context: Context, id: Int, titulo: String, texto: String) {
        if (!estanActivas(context)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permiso = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            )
            if (permiso != PackageManager.PERMISSION_GRANTED) return
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        crearCanal(context)
        val notificacion = NotificationCompat.Builder(context, CANAL_ID)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notificacion)
        } catch (_: SecurityException) {
            // El permiso pudo revocarse entre la comprobación y el envío.
        }
    }
}
