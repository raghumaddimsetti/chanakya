package ai.chanakya.astra

import android.content.Context
import android.net.Uri
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object OnDevice {
    private fun path(c: Context) = File(c.noBackupFilesDir, "assistant.task")

    fun installed(c: Context) = path(c).isFile

    @Synchronized fun remove(c: Context) = path(c).delete()

    @Synchronized
    fun install(c: Context, uri: Uri) {
        val dest = path(c)
        val tmp = File(dest.parentFile, "incoming.task")
        try {
            requireNotNull(c.contentResolver.openInputStream(uri)).use { input ->
                tmp.outputStream().use { out ->
                    val buffer = ByteArray(65536)
                    var size = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        size += n
                        require(size <= 4_294_967_296L)
                        out.write(buffer, 0, n)
                    }
                    require(size > 0)
                }
            }
            engine(c, tmp).close()
            Files.move(
                tmp.toPath(),
                dest.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } finally {
            tmp.delete()
        }
    }

    private fun engine(c: Context, f: File) =
        LlmInference.createFromOptions(
            c.applicationContext,
            LlmInference.LlmInferenceOptions.builder()
                .setModelPath(f.absolutePath)
                .setMaxTokens(768)
                .build(),
        )

    @Synchronized
    fun ask(c: Context, text: String): String {
        val model = engine(c, path(c))
        try {
            return model.generateResponse(text.take(600))
        } finally {
            model.close()
        }
    }
}
