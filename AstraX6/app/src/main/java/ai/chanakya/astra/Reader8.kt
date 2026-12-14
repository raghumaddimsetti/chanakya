package ai.chanakya.astra

import android.content.Context
import android.net.Uri
import android.os.Build

object Reader8 {
  fun read(c: Context, u: Uri): String {
    require(u.scheme == "content")
    val resolver = c.contentResolver
    val raw =
        if (resolver.getType(u) == "application/pdf") {
          require(Build.VERSION.SDK_INT >= 35) {
            "PDF needs Android 15+. Use a text file or Vision."
          }
          requireNotNull(resolver.openFileDescriptor(u, "r")).use { fd ->
            require(fd.statSize in 1..25000000)
            android.graphics.pdf.PdfRenderer(fd).use { pdf ->
              buildString {
                for (i in 0 until minOf(80, pdf.pageCount)) {
                  pdf.openPage(i).use { p ->
                    appendLine("Page " + (i + 1))
                    var count = 0
                    for (block in p.textContents) {
                      if (length >= 120000) break
                      appendLine(block.text.take(120000 - length))
                      count++
                    }
                    if (count == 0) appendLine("[No text]")
                  }
                  if (length >= 120000) break
                }
              }
            }
          }
        } else
            requireNotNull(resolver.openInputStream(u)).bufferedReader().use { r ->
              buildString {
                val b = CharArray(4096)
                while (length < 120000) {
                  val n = r.read(b)
                  if (n < 0) break
                  append(b, 0, n)
                }
              }
            }
    return raw.take(120000).trim().also { require(it.isNotBlank()) }
  }
}
