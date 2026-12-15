package ai.chanakya.astra

object Smart {
  val commands =
      mapOf(
          "my location" to "Location",
          "నా లొకేషన్ చెప్పు" to "Location",
          "నా location చెప్పు" to "Location",
          "where am i" to "Location",
          "my meetings" to "Calendar",
          "meetings today" to "Calendar",
          "నా మీటింగ్స్" to "Calendar",
          "నోటిఫికేషన్లు చూపించు" to "Notifications",
          "నా లొకేషన్" to "Location",
          "my missed calls" to "Calls",
          "who called" to "Calls",
          "read sms" to "Inbox",
          "unread sms" to "Inbox",
          "my notifications" to "Notifications",
          "unread notifications" to "Notifications",
          "share screen" to "Screen",
          "open document" to "File",
          "meeting mode" to "Meeting",
          "night mode" to "Night",
          "normal mode" to "Normal",
          "battery saver" to "Saver",
          "who called me" to "Calls",
          "check sms" to "Inbox",
          "open camera" to "Camera",
          "smart desk" to "Desk")

  fun alias(s: String) =
      when (val a = Routines.key(s)) {
        "అమ్మ",
        "mummy",
        "माँ",
        "mom",
        "mother" -> "amma"
        "నాన్న",
        "dad",
        "daddy",
        "డాడీ",
        "पापा",
        "father" -> "nanna"
        "teacher" -> "sir"
        "office contact" -> "manager"
        else -> a
      }

  val prefix =
      Regex(
          "^(call|dial|sms|message|text|whatsapp|కాల్|మెసేజ్) (?:to )?(.+)$",
          RegexOption.IGNORE_CASE)
  val suffix =
      Regex(
          "^(?:నా |my )?(.+?)(?: కి| కు|కి|కు| ki| ku)? (call|sms|message|whatsapp|కాల్|మెసేజ్)(?: chey[iy]?| chay| చేయి| చెయ్| చేయండి| పెట్టు)?$",
          RegexOption.IGNORE_CASE)

  fun parse(raw: String): Action.Smart? {
    Astra8.route(raw)?.let {
      return it
    }
    CompanionV5.route(raw)?.let {
      return it
    }
    val s = Routines.key(raw)
    commands[s]?.let {
      return Action.Smart(it)
    }
    if (listOf("tomorrow", "repu", "రేపు").any { s.contains(it) } &&
        (s.contains("interview") || s.contains("ఇంటర్వ్యూ")))
        return Action.Smart("Interview")
    val parts =
        raw.trim()
            .split(Regex(":| saying | అని చెప్పు | అని మెసేజ్ పంపు ", RegexOption.IGNORE_CASE), 2)
    val direct =
        Regex(
                "^(.+?)(?:కి|కు| ki| ku) (.+?) (?:అని|ani) (మెసేజ్|message|sms|whatsapp) (?:పంపు|చేయి|pampu|chey)$",
                RegexOption.IGNORE_CASE)
            .matchEntire(raw.trim())
    if (direct != null)
        return Action.Smart(
            if (direct.groupValues[3].equals("whatsapp", true)) "WhatsApp" else "SMS",
            alias(direct.groupValues[1]),
            direct.groupValues[2])
    val base = Routines.key(parts.first())
    val m = suffix.matchEntire(base)
    val p = prefix.matchEntire(base)
    val verb = m?.groupValues?.get(2) ?: p?.groupValues?.get(1) ?: return null
    val who = (m?.groupValues?.get(1) ?: p!!.groupValues[2]).removePrefix("my ").removePrefix("నా ")
    if (who in listOf("history", "log", "messages", "me", "back") ||
        who.length > 64 ||
        verb == "whatsapp" && parts.size == 1 && m == null)
        return null
    val kind =
        when (verb) {
          "call",
          "dial",
          "కాల్" -> "Call"
          "whatsapp" -> "WhatsApp"
          else -> "SMS"
        }
    return Action.Smart(kind, alias(who), parts.getOrNull(1)?.trim().orEmpty())
  }

  fun number(s: String) =
      s.replace(Regex("[ ()-]"), "").takeIf { it.matches(Regex("[+]?[0-9]{3,15}")) }

  fun sensitive(s: String) =
      Regex("(?i)otp|password|passcode|verification code|\\bpin\\b|ఓటీపీ|పిన్|[0-9]{4,}")
          .containsMatchIn(s)
}
