package ai.chanakya.astra

import android.annotation.SuppressLint
import android.content.Context
import android.media.*
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.util.zip.ZipInputStream

/** Called on one worker. Always release the input before Android speech takes over. */
internal class VoskWake(private val context: Context) {
    private var model: Model? = null

    private fun load(): Model {
        val dir = File(context.noBackupFilesDir, "vosk-in-0.4")
        if (!dir.isDirectory) {
            val tmp = File(context.noBackupFilesDir, "vosk-unpacking")
            tmp.deleteRecursively()
            check(tmp.mkdirs())
            ZipInputStream(context.assets.open("chanakaya-in.zip")).use { input ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val file = File(tmp, entry.name.substringAfter('/'))
                    require(file.canonicalPath.startsWith(tmp.canonicalPath + File.separator))
                    file.parentFile?.mkdirs()
                    file.outputStream().use { input.copyTo(it) }
                }
            }
            check(File(tmp,"am/final.mdl").isFile && tmp.renameTo(dir))
        }
        return Model(dir.absolutePath)
    }

    @SuppressLint("MissingPermission")
    fun listen(phrases: List<String> = VoiceControl.sounds, match: (String) -> Boolean = VoiceControl::wake, onSamples: (ShortArray,Int) -> Unit = { _,_ -> }, active: () -> Boolean): Boolean {
        val loaded = model ?: load().also { model = it }
        if (!active()) return false
        val grammar = JSONArray(phrases + "[unk]").toString()
        Recognizer(loaded, 16000f, grammar).use { decoder ->
            val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT)
            check(min > 0)
            val mic = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(8192,min*2))
            try {
                check(mic.state == AudioRecord.STATE_INITIALIZED)
                mic.startRecording()
                check(mic.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                val samples = ShortArray(1600)
                var prior = ""
                while (active()) {
                    val n = mic.read(samples,0,samples.size)
                    check(n > 0)
                    onSamples(samples,n)
                    val final = decoder.acceptWaveForm(samples,n)
                    val text = if (final) JSONObject(decoder.result).optString("text")
                        else JSONObject(decoder.partialResult).optString("partial")
                    if ((final || prior == text) && match(text)) return true
                    prior = if (final) "" else text
                }
            } finally {
                runCatching { mic.stop() }
                mic.release()
            }
        }
        return false
    }
    fun close() { model?.close(); model = null }
}
