// thought up by human, coded by ai
package de.rollernavi.navigation

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * German voice announcements. Uses the navigation audio channel so they also play
 * on a connected Bluetooth headset (helmet). Music is ducked while speaking.
 */
class Sprache(context: Context) : TextToSpeech.OnInitListener {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attribute = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val fokus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attribute)
        .build()
    private val tts = TextToSpeech(context.applicationContext, this)
    private var bereit = false

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        tts.language = Locale.GERMAN
        tts.setAudioAttributes(attribute)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                audio.abandonAudioFocusRequest(fokus)
            }
            @Deprecated("Required override")
            override fun onError(utteranceId: String?) {
                audio.abandonAudioFocusRequest(fokus)
            }
        })
        bereit = true
    }

    /** Speaks [text]; [lautstaerke] is relative to the navigation volume (0..1). */
    fun sage(text: String, lautstaerke: Float = 1f) {
        if (!bereit) return
        audio.requestAudioFocus(fokus)
        val parameter = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, lautstaerke.coerceIn(0.1f, 1f)) }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, parameter, "rollernavi")
    }

    fun beende() {
        tts.stop()
        tts.shutdown()
        audio.abandonAudioFocusRequest(fokus)
    }
}
