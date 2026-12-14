package `in`.chanakya.assistance.voice

import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import java.util.Locale

enum class VoiceTrigger { ORB, FOREGROUND_SHAKE, HOME_WIDGET }

object TeluguVoice {
    const val LANGUAGE = "te-IN"

    fun recognitionRequest() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE)
    }

    fun configureSpeech(engine: TextToSpeech): Boolean {
        if (engine.setLanguage(Locale.forLanguageTag(LANGUAGE)) < 0) return false
        return engine.setSpeechRate(0.88f) == TextToSpeech.SUCCESS
    }
}
