package com.gcordero.gymtracker.data.util

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent

/**
 * Envía eventos de tecla multimedia (los mismos que emite un botón de auriculares
 * Bluetooth) para que el sistema los enrute a la app de música activa en ese momento.
 * No requiere permisos especiales ni saber qué app está sonando.
 */
object MediaKeyDispatcher {

    fun skipNext(context: Context) = send(context, KeyEvent.KEYCODE_MEDIA_NEXT)
    fun skipPrevious(context: Context) = send(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    fun playPause(context: Context) = send(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)

    private fun send(context: Context, keyCode: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val eventTime = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
    }
}
