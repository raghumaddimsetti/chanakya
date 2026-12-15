package `in`.chanakya.assistance.wake

import android.content.Context
import android.media.*
import android.os.*
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/** Worker owns the native handles and releases the microphone before dispatch. */
internal class OfflineWake(private val app:Context, private val callMode:Boolean=false) {
    private val executor=Executors.newSingleThreadExecutor()
    private val revision=AtomicLong()
    private val main=Handler(Looper.getMainLooper())
    private var model:Model?=null
    private val cpu=app.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Chanakya:LocalDetector")
    private fun unpack():File {
        val hash=app.assets.open("wake_model.sha256").bufferedReader().use { it.readText().trim() }
        val dir=File(app.noBackupFilesDir,"wake-$hash")
        if(File(dir,"ready").exists()) return dir
        fun copy(asset:String,target:File) {
            val names=app.assets.list(asset).orEmpty()
            if(names.isEmpty()) app.assets.open(asset).use { src -> target.outputStream().use { src.copyTo(it) } }
            else {
                target.mkdirs()
                names.forEach { copy("$asset/$it",File(target,it)) }
            }
        }
        synchronized(OfflineWake::class.java) {
            if(!File(dir,"ready").exists()) {
                copy("wake_model",dir)
                check(File(dir,"am/final.mdl").length()>0)
                File(dir,"ready").writeText(hash)
            }
        }
        return dir
    }

    fun stop() { revision.incrementAndGet() }
    fun start(result:(Boolean)->Unit) {
        val id=revision.incrementAndGet()
        executor.execute {
            if(revision.get()!=id) return@execute
            val hit=runCatching {
                cpu.acquire()
                val m=model ?: Model(unpack().absolutePath).also { model=it }
                if(revision.get()!=id) return@runCatching false
                detect(m,id)
            }.getOrDefault(false)
            if(cpu.isHeld) cpu.release()
            main.post { if(revision.get()==id) result(hit) }
        }
    }
    @android.annotation.SuppressLint("MissingPermission")
    private fun detect(m:Model,id:Long):Boolean {
        val grammar=org.json.JSONArray((if(callMode) `in`.chanakya.assistance.guard.ShieldRules.phrases else VoiceCommands.phrases) + "[unk]").toString()
        val decoder=Recognizer(m,16000f,grammar)
        try {
            val min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
            check(min>0)
            val mic=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,
                AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(min*2,8192))
            try {
                check(mic.state==AudioRecord.STATE_INITIALIZED)
                mic.startRecording()
                check(mic.recordingState==AudioRecord.RECORDSTATE_RECORDING)
                val buffer=ShortArray(1600)
                var previous=""
                var quiet=0
                while(id==revision.get()) {
                    val n=mic.read(buffer,0,buffer.size)
                    check(n>0)
                    if(callMode) {
                        quiet=if((0 until n).all { buffer[it].toInt()==0 }) quiet+n else 0
                        if(quiet>=48000) return false
                    }
                    val final=decoder.acceptWaveForm(buffer,n)
                    val text=if(final) JSONObject(decoder.result).optString("text")
                        else JSONObject(decoder.partialResult).optString("partial")
                    val match=if(callMode) `in`.chanakya.assistance.guard.ShieldRules.danger(text) else VoiceCommands.wake(text)
                    if(match && (final || previous==text)) return true
                    previous=if(final) "" else text
                }
                return false
            } finally {
                runCatching { mic.stop() }
                mic.release()
            }
        } finally { decoder.close() }
    }
    fun close() {
        stop()
        executor.execute { model?.close(); model=null }
        executor.shutdown()
    }
}
