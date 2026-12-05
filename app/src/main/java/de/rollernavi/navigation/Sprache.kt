package de.rollernavi.navigation

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Sprachansagen auf Deutsch. Läuft über den Audiokanal für Navigation,
 * damit Ansagen auch über ein verbundenes Bluetooth-Headset (Helm) kommen.
 * Musik wird während der Ansage leiser gestellt.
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
            @Deprecated("Pflicht-Override")
            override fun onError(utteranceId: String?) {
                audio.abandonAudioFocusRequest(fokus)
            }
        })
        bereit = true
    }

    fun sage(text: String) {
        if (!bereit) return
        audio.requestAudioFocus(fokus)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "rollernavi")
    }

    fun beende() {
        tts.stop()
        tts.shutdown()
        audio.abandonAudioFocusRequest(fokus)
    }
}
