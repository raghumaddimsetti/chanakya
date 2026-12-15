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
internal class VoskWake(private val context: Context, private val commandModel: Boolean = false) {
    private var model: Model? = null

    fun prepare() { if (model == null) model = load() }

    private fun load(): Model {
        val dir = File(context.noBackupFilesDir, if (commandModel) "vosk-us-0.15" else "vosk-in-0.4")
        if (!dir.isDirectory) {
            val tmp = File(context.noBackupFilesDir, dir.name + "-unpacking")
            tmp.deleteRecursively()
            check(tmp.mkdirs())
            ZipInputStream(context.assets.open(if (commandModel) "chanakaya-us.zip" else "chanakaya-in.zip")).use { input ->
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
    fun listen(phrases: List<String> = VoiceControl.sounds, match: (String) -> Boolean = VoiceControl::wake, onSamples: (ShortArray,Int) -> Unit = { _,_ -> }, finalOnly: Boolean = false, active: () -> Boolean): Boolean {
        val loaded = model ?: load().also { model = it }
        if (!active()) return false
        val grammar = JSONArray(phrases + "[unk]").toString()
        Recognizer(loaded, 16000f, grammar).use { decoder ->
            if (finalOnly) decoder.setWords(true)
            // Give the acoustic model a baseline before a short first syllable.
            if (commandModel) decoder.acceptWaveForm(ShortArray(3200),3200)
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
                    if (finalOnly && !final) continue
                    val data = JSONObject(if (final) decoder.result else decoder.partialResult)
                    var text = data.optString(if (final) "text" else "partial")
                    if (finalOnly && (text.endsWith("help") || text.endsWith("emergency"))) {
                        val words = data.optJSONArray("result") ?: continue
                        val word = words.optJSONObject(words.length()-1) ?: continue
                        if (!Rescue.clearWord(word.optString("word"),word.optDouble("conf"),
                                word.optDouble("end") - word.optDouble("start"))) {
                            if (text.endsWith(" help")) text = text.removeSuffix(" help") else continue
                        }
                    }
                    if ((final || (!finalOnly && prior == text)) && match(text)) return true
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
