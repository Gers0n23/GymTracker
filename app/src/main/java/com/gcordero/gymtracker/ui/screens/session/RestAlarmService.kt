package com.gcordero.gymtracker.ui.screens.session

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.gcordero.gymtracker.R
import com.gcordero.gymtracker.data.util.RestAlarmPreferences

/**
 * Suena y vibra en loop cuando termina el descanso, hasta que el usuario vuelve
 * a la app (se detiene sola) o se acaba el tiempo máximo de seguridad.
 * Así la alarma "pega" incluso si el usuario se fue a otra app (ej. YouTube).
 */
class RestAlarmService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private val stopHandler = Handler(Looper.getMainLooper())
    private val safetyStopRunnable = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        playTone()
        vibrateLoop()
        stopHandler.removeCallbacks(safetyStopRunnable)
        stopHandler.postDelayed(safetyStopRunnable, MAX_DURATION_MS)

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopHandler.removeCallbacks(safetyStopRunnable)
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        mediaPlayer?.release()
        mediaPlayer = null
        vibrator().cancel()
        super.onDestroy()
    }

    private fun playTone() {
        try {
            mediaPlayer?.release()
            val player = MediaPlayer()
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            player.setDataSource(this, RestAlarmPreferences.getToneUri(this))
            player.isLooping = true
            player.setOnPreparedListener { it.start() }
            player.prepareAsync()
            mediaPlayer = player
        } catch (_: Exception) {}
    }

    private fun vibrator(): Vibrator {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    private fun vibrateLoop() {
        try {
            val timings = longArrayOf(0, 700, 300)
            val amplitudes = intArrayOf(0, 255, 0)
            // repeat = 0 -> repite el patrón indefinidamente desde el índice 0
            vibrator().vibrate(VibrationEffect.createWaveform(timings, amplitudes, 0))
        } catch (_: Exception) {}
    }

    private fun buildNotification(): Notification {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Alarma de descanso",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alarma sonora cuando termina el descanso entre series"
            setSound(null, null) // el sonido se reproduce manualmente en loop, no por el canal
            enableVibration(false) // la vibración también se maneja manualmente en loop
        }
        notificationManager.createNotificationChannel(channel)

        val stopIntent = Intent(this, RestAlarmService::class.java).apply { action = ACTION_STOP }
        val stopPendingIntent = PendingIntent.getService(
            this, 0, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentPendingIntent = PendingIntent.getActivity(
            this, 0, contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("¡Tiempo de descanso terminado!")
            .setContentText("¡Vuelve a entrenar! 💪")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Detener", stopPendingIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "rest_alarm_channel"
        const val NOTIFICATION_ID = 1002
        const val ACTION_STOP = "com.gcordero.gymtracker.action.STOP_REST_ALARM"
        private const val MAX_DURATION_MS = 45_000L

        fun start(context: Context) {
            val intent = Intent(context, RestAlarmService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RestAlarmService::class.java))
        }
    }
}
