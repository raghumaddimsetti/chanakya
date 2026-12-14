package ai.chanakya.astra

object Astra6 {
  val formats =
      listOf("Website", "Android starter", "Résumé", "Business plan", "Slides", "Document")
  val instructions =
      listOf(
          "Write a complete responsive single-page website in a single fenced html block, inline CSS. No remote resources.",
          "Give a Kotlin Android starter with file paths, build setup and one test. Put code in language-labelled fences.",
          "Write a clean resume. Never invent credentials, dates or results.",
          "Write a practical business plan with audience, validation experiments, costs and clearly labelled assumptions.",
          "Make six slides with one short title and up to three bullets each. Separate slides by a line containing only --- .",
          "Create a clean document with descriptive headings and actionable details.")

  fun html(text: String) =
      text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

  fun slides(text: String): String {
    val pages =
        text.split(Regex("(?m)^---[ \\t]*$")).filter { it.isNotBlank() }.ifEmpty { listOf(text) }
    return "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><style>html{scroll-snap-type:y mandatory}body{margin:0;background:#080f24;color:white;font:clamp(18px,3vw,42px)/1.5 sans-serif}section{box-sizing:border-box;padding:10vw;min-height:100vh;scroll-snap-align:start;white-space:pre-wrap;background:radial-gradient(at top right,#333572,transparent 68%)}small{color:#77e2ff}</style>" +
        pages
            .mapIndexed { i, s ->
              "<section><small>ASTRA X   /   " +
                  (i + 1) +
                  "</small><h2>" +
                  html(s.trim().substringBefore('\n')) +
                  "</h2>" +
                  html(s.trim().substringAfter('\n', "")) +
                  "</section>"
            }
            .joinToString("")
  }

  fun streak(dates: Set<Long>, today: Long): Int {
    var day = if (today in dates) today else today - 1
    var n = 0
    while (day in dates) {
      day--
      n++
    }
    return n
  }

  fun recall(values: List<String>, q: String) =
      values.filter { it.contains(q.trim(), true) }.take(20)
}
