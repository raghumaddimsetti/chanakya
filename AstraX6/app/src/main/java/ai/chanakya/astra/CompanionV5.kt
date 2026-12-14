package ai.chanakya.astra

object CompanionV5 {
  val routes =
      mapOf(
          "my life" to "Life6",
          "నా జీవితం" to "Life6",
          "create studio" to "Create6",
          "privacy centre" to "Privacy6",
          "my habits" to "Habits6",
          "my budget" to "Budget6",
          "నా బడ్జెట్" to "Budget6",
          "smart recall" to "Recall6",
          "daily briefing" to "Brief",
          "my day" to "Brief",
          "ఈ రోజు నా పనులు" to "Brief",
          "good morning" to "Brief",
          "శుభోదయం" to "Brief",
          "upsc" to "Civil",
          "civil services" to "Civil",
          "revision mode" to "Civil",
          "study sprint" to "Sprint",
          "focus session" to "Sprint",
          "screen help" to "Screen",
          "read selected sms" to "Inbox",
          "caller assistant" to "Caller",
          "offline chat" to "Local",
          "project developer" to "Dev",
          "what do you remember about me" to "Memory",
          "forget this" to "Memory",
          "voice settings" to "Hub",
          "live conversation" to "Live",
          "start my day" to "Brief")

  fun route(raw: String): Action.Smart? {
    val s = Routines.key(raw)
    routes[s]?.let {
      return Action.Smart(it)
    }
    if (s.startsWith("i feel ") || s.startsWith("నాకు ") || s.startsWith("i am feeling "))
        CompanionTools.suggest(s)?.let {
          return Action.Smart("Emotion", it.toString())
        }
    return null
  }

  fun scene(car: Boolean, quiet: Boolean, focus: Boolean, hour: Int) =
      when {
        car -> "Driving"
        quiet -> "Meeting"
        focus -> "Study"
        hour >= 22 || hour < 6 -> "Night"
        else -> "Normal"
      }

  fun cues(text: String) =
      Regex(
              """(?i)\b(always|never|all|only|none|every|must|entirely|exclusively)\b|మాత్రమే|ఎల్లప్పుడూ|ఎప్పుడూ|ప్రతి""")
          .findAll(text)
          .map { it.value.lowercase() }
          .distinct()
          .toList()

  fun repo(s: String) =
      s.trim().removePrefix("https://github.com/").removeSuffix("/").takeIf {
        it.matches(Regex("[A-Za-z0-9-]{1,39}/[A-Za-z0-9_][A-Za-z0-9_.-]{0,99}"))
      }

  fun history(previous: String, newText: String) =
      if (previous.isEmpty()) newText.take(580)
      else "Earlier: " + previous.takeLast(220) + "\nUser: " + newText.take(350)

  val quiz =
      listOf(
          Triple(
              "Polity",
              "All fundamental rights are available only to citizens.",
              "False • Check scope. Some rights, including equality before the law in Article 14, apply to persons."),
          Triple(
              "Geography",
              "All lines of longitude meet at the poles.",
              "True • An absolute word can describe a definition correctly."),
          Triple(
              "Economy",
              "A fall in the inflation rate always means the price level has fallen.",
              "False • Prices can rise more slowly while inflation stays positive."),
          Triple(
              "Environment",
              "Every food chain has exactly three trophic levels.",
              "False • Food chains vary in length."),
          Triple(
              "Polity",
              "The Rajya Sabha is a permanent House.",
              "True • Members retire in rotation."),
          Triple(
              "Geography",
              "The equator divides Earth into the Northern and Southern hemispheres.",
              "True • Check the definition instead of guessing from wording."))
}
