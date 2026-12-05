// thought up by human, coded by ai
package de.rollernavi.navigation

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import de.rollernavi.MainActivity
import de.rollernavi.R

/**
 * Foreground service that keeps navigation and ride recording alive while the
 * screen is locked (N4). The location listener itself lives in the view model;
 * this service only keeps the process in the foreground and shows the notification.
 */
class FahrtDienst : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = benachrichtigung(this, intent?.getStringExtra(TEXT) ?: "Fahrt läuft")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(ID, n)
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val ID = 1
        private const val KANAL = "fahrt"
        private const val TEXT = "text"

        fun starte(context: Context, text: String) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, FahrtDienst::class.java).putExtra(TEXT, text))
            } catch (e: Exception) {
                // Starting may be refused in rare states; navigation still works while the screen is on
            }
        }

        fun aktualisiere(context: Context, text: String) {
            context.getSystemService(NotificationManager::class.java)?.notify(ID, benachrichtigung(context, text))
        }

        fun stoppe(context: Context) {
            context.stopService(Intent(context, FahrtDienst::class.java))
        }

        private fun benachrichtigung(context: Context, text: String): Notification {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm?.getNotificationChannel(KANAL) == null) {
                nm?.createNotificationChannel(NotificationChannel(KANAL, "Navigation", NotificationManager.IMPORTANCE_LOW))
            }
            val oeffnen = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            return NotificationCompat.Builder(context, KANAL)
                .setSmallIcon(R.drawable.ic_roller_glyph)
                .setContentTitle("Roller-Navi")
                .setContentText(text)
                .setContentIntent(oeffnen)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
                .build()
        }
    }
}
