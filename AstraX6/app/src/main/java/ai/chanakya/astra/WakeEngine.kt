package ai.chanakya.astra

import ai.picovoice.porcupine.PorcupineManager
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.concurrent.Executors

class WakeEngine(
    private val context: Context,
    private val onWake: () -> Unit,
    private val error: () -> Unit,
) {
    companion object {
        @Volatile var access = ""

        fun file(c: Context) = File(c.noBackupFilesDir, "chanakya.ppn")

        fun import(c: Context, uri: Uri) {
            val temp = File(c.noBackupFilesDir, "import.ppn")
            try {
                requireNotNull(c.contentResolver.openInputStream(uri)).use { src ->
                    temp.outputStream().use { out ->
                        val bytes = ByteArray(8192)
                        while (true) {
                            val n = src.read(bytes)
                            if (n < 0) break
                            out.write(bytes, 0, n)
                            require(temp.length() <= 2097152L)
                        }
                    }
                }
                require(temp.length() > 0 && temp.renameTo(file(c)))
            } finally {
                temp.delete()
            }
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var closed = false
    private var manager: PorcupineManager? = null

    fun start() {
        val key = access
        worker.execute {
            try {
                if (manager == null)
                    manager =
                        PorcupineManager.Builder()
                            .setAccessKey(key)
                            .setKeywordPath(file(context).absolutePath)
                            .build(context) { _ ->
                                main.post {
                                    if (!closed)
                                        worker.execute {
                                            runCatching { manager?.stop() }
                                                .onSuccess { main.post { if (!closed) onWake() } }
                                                .onFailure { fail() }
                                        }
                                }
                            }
                if (!closed) manager?.start()
            } catch (e: Exception) {
                fail()
            } catch (e: LinkageError) {
                fail()
            }
        }
    }

    private fun fail() {
        main.post { if (!closed) error() }
    }

    fun release() {
        closed = true
        worker.execute {
            runCatching { manager?.stop() }
            runCatching { manager?.delete() }
        }
        worker.shutdown()
    }
}
