package ai.chanakya.astra
object Astra8 {
  val routes =
      mapOf(
          "command centre" to 21,
          "phone operator" to 21,
          "my library" to 180,
          "నా పుస్తకాలు" to 180,
          "knowledge library" to 180,
          "my business" to 181,
          "నా వ్యాపారం" to 181,
          "my money" to 182,
          "my finances" to 182,
          "career coach" to 183,
          "ai twin" to 184,
          "family circle" to 185,
          "call notes" to 186,
          "screen copilot" to 187,
          "wifi settings" to 188,
          "wi-fi settings" to 188,
          "bluetooth settings" to 189,
          "study time" to 190,
          "office mode" to 191,
          "private mode" to 192,
          "interview practice" to 183,
          "చదువుకునే సమయం" to 190)

  fun route(text: String): Action.Smart? {
    val s = Routines.key(text)
    routes[s]?.let {
      return Action.Smart("V8", it.toString())
    }
    if (s.startsWith("routine ")) return Action.Smart("V8", "193", s.removePrefix("routine "))
    return null
  }

  fun safe(s: String) =
      s.replace(Regex("""(?i)[\w.+-]+@[\w.-]+\.[a-z]{2,}"""), "[email]")
          .replace(
              Regex("""(?i)(otp|password|passcode|pin|cvv|ఓటీపీ|పిన్)\s*[:=-]?\s*\S+"""),
              "[private]")
          .replace(Regex("""\+?\d(?:[ -]?\d){5,}"""), "[number]")

  fun matches(text: String, query: String): List<String> {
    val words =
        query.trim().lowercase().split(Regex("\\s+")).filter { it.length > 1 }.distinct().take(12)
    return text
        .chunked(700)
        .mapIndexed { i, s -> Pair(words.count { s.contains(it, true) }, "§" + (i + 1) + "  " + s) }
        .filter { it.first > 0 }
        .sortedByDescending { it.first }
        .take(4)
        .map { it.second }
  }

  fun stock(initial: Int, delta: Int) =
      (initial.toLong() + delta).also { require(it in 0..1000000) }.toInt()

  fun profit(sales: Long, cost: Long) = sales - cost

  fun advice(misses: Int, due: Int, focus: Boolean, low: Boolean) =
      when {
        low -> "Battery saver is active. Try offline revision."
        focus -> "Your focus timer is running. Continue the session."
        misses > 0 -> "Revisit your most missed civil services statement."
        due > 0 -> "$due questions due. Review five now."
        else -> "Choose one small goal for the next seven days."
      }

  fun rubric(s: String): List<String> {
    val t = s.lowercase()
    return listOf(
            "Skills" to listOf("skill", "technology", "stack"),
            "Experience" to listOf("experience", "intern", "worked"),
            "Education" to listOf("degree", "education", "college"),
            "Projects" to listOf("built", "project", "created"),
            "Measured results" to listOf("%", "increased", "reduced"))
        .filter { it.second.none { word -> t.contains(word) } }
        .map { it.first }
  }

  fun delay(n: Int) =
      when (n) {
        0 -> 250L
        1 -> 500L
        2 -> 1000L
        else -> 3000L
      }
}
