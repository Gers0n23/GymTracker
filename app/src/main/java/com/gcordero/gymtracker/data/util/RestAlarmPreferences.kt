package com.gcordero.gymtracker.data.util

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri

/**
 * Guarda el tono elegido por el usuario para la alarma de fin de descanso.
 * Si no se ha elegido ninguno, se usa el tono de alarma por defecto del sistema.
 */
object RestAlarmPreferences {
    private const val PREFS_NAME = "gymtracker_alarm_prefs"
    private const val KEY_TONE_URI = "rest_alarm_tone_uri"

    fun getToneUri(context: Context): Uri {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_TONE_URI, null)
        if (stored != null) {
            return Uri.parse(stored)
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    fun setToneUri(context: Context, uri: Uri?) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_TONE_URI, uri?.toString()).apply()
    }

    fun getToneName(context: Context): String {
        return try {
            RingtoneManager.getRingtone(context, getToneUri(context))?.getTitle(context)
                ?: "Tono por defecto"
        } catch (_: Exception) {
            "Tono por defecto"
        }
    }
}
