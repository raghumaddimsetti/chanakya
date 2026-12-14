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
        select(engine,false)
        engine.setPitch(1.12f)
        return engine.setSpeechRate(0.96f) == TextToSpeech.SUCCESS
    }

    fun select(engine:TextToSpeech, localOnly:Boolean):Boolean = runCatching {
        val voices=engine.voices.orEmpty().filter {
            it.locale.language=="te" && (!localOnly || !it.isNetworkConnectionRequired) &&
                "notInstalled" !in it.features.orEmpty()
        }
        voices.sortedWith(compareByDescending<android.speech.tts.Voice> { it.quality }
            .thenByDescending { it.name.contains("female",true) || it.name.contains("neural",true) }
            .thenByDescending { it.isNetworkConnectionRequired }
            .thenBy { it.latency }).any { engine.setVoice(it)==TextToSpeech.SUCCESS }
    }.getOrDefault(false)

}
