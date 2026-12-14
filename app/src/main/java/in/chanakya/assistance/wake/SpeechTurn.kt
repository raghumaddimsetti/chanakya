package `in`.chanakya.assistance.wake

import android.content.Context
import android.os.*
import android.speech.tts.TextToSpeech
import `in`.chanakya.assistance.voice.TeluguVoice

fun Context.pulse(route:Route) {
    val warning=route==Route.SCAM || route==Route.CRISIS
    if(!warning && route!=Route.CALM) return
    runCatching {
        getSystemService(Vibrator::class.java)?.vibrate(
            VibrationEffect.createOneShot(if(warning) 75L else 45L,if(warning) 110 else 65))
    }
}

// Main thread only. Both the stream and playback must finish before the mic opens.
class SpeechTurn(private val engine:TextToSpeech?, private val done:(Boolean)->Unit) {
    private val handler=Handler(Looper.getMainLooper())
    private val queue=ArrayDeque<Brain.Answer>()
    private var id:String?=null
    private var ended=false
    private var failed=false
    private var closed=false
    private var local=false
    private val timeout=Runnable { engine?.stop(); finish(false) }
    fun add(line:Brain.Answer) {
        if(closed) return
        queue.addLast(line)
        pump()
    }
    fun end() { ended=true; pump() }
    fun cancel() { closed=true; handler.removeCallbacks(timeout); queue.clear() }
    private fun finish(ok:Boolean) { if(!closed) {
        if(!ok) failed=true
        if(ended) { cancel(); done(ok && !failed) }
    } }
    private fun pump() {
        if(failed) return finish(false)
        if(closed || id!=null) return
        val line=queue.firstOrNull()
        if(line==null) { if(ended) finish(true); return }
        val speaker=engine ?: return finish(false)
        speaker.toneFor(line.route)
        val key=java.util.UUID.randomUUID().toString()
        id=key
        handler.postDelayed(timeout,30000)
        if(speaker.speak(line.text,TextToSpeech.QUEUE_ADD,null,key)!=TextToSpeech.SUCCESS) complete(key,false)
    }
    fun complete(key:String?,ok:Boolean) {
        if(closed || key==null || key!=id) return
        handler.removeCallbacks(timeout)
        id=null
        if(ok) queue.removeFirst()
        else if(!local && engine!=null && TeluguVoice.select(engine,true)) local=true
        else return finish(false)
        pump()
    }
}
