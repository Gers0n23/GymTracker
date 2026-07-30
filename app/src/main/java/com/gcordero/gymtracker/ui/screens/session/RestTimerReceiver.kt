package com.gcordero.gymtracker.ui.screens.session

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Disparado por AlarmManager solo cuando el proceso murió o el dispositivo
 * está en Doze profundo (el ViewModel ya no puede correr su propio contador).
 * Arranca RestAlarmService, que es quien realmente suena/vibra en loop.
 */
class RestTimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        RestAlarmService.start(context)
    }
}
