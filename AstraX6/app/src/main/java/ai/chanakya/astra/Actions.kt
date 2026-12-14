package ai.chanakya.astra

sealed class Action(val preview: String) {
  class Alarm(val hour: Int, val minute: Int) :
      Action("Open Clock for %02d:%02d • next occurrence".format(hour, minute))

  class Timer(val minutes: Int) : Action("Open Clock for a $minutes minute timer")

  class Dial(val number: String) : Action("Open dialer • $number")

  class Share(val message: String) : Action("Choose a WhatsApp recipient for:\n$message")

  class Launch(val name: String, val pkg: String) : Action("Open $name")

  class Expense(val paise: Long, val category: String) :
      Action("Save today • $category • " + Ledger.money(paise))

  class Lamp(val on: Boolean) :
      Action(if (on) "Switch your configured light on" else "Switch your configured light off")

  class Routine(val index: Int) : Action(Routines.modes[index])

  class Smart(val kind: String, val who: String = "", val body: String = "") : Action("$kind $who")

  class Help(text: String) : Action(text)
}

object Actions {
  val apps =
      mapOf(
          "youtube" to "com.google.android.youtube",
          "whatsapp" to "com.whatsapp",
          "maps" to "com.google.android.apps.maps",
          "chrome" to "com.android.chrome",
          "gmail" to "com.google.android.gm",
      )
  private val groups =
      mapOf(
          "food" to "Food",
          "groceries" to "Food",
          "కిరాణా" to "Food",
          "travel" to "Travel",
          "study" to "Study",
          "bills" to "Bills",
          "shopping" to "Shopping",
          "other" to "Other",
      )

  fun parse(raw: String): Action? {
    val s = raw.trim().trimEnd('?', '!').trim()
    val t = s.lowercase().removeSuffix(".")
    if (t == "light on" || t == "light off") return Action.Lamp(t == "light on")
    Regex("""(?:open (.+)|(.+) open (?:chey|చేయి))""").matchEntire(t)?.let {
      val name = it.groupValues[1].ifEmpty { it.groupValues[2] }
      return apps[name]?.let { pkg -> Action.Launch(name, pkg) }
          ?: Action.Help("Supported apps: " + apps.keys.joinToString())
    }
    if (t.startsWith("call ") || t.startsWith("dial ")) {
      val number = t.substringAfter(' ').replace(Regex("""[ ()-]"""), "")
      return if (number.matches(Regex("""\+?[0-9]{3,15}"""))) Action.Dial(number)
      else Action.Help("Use call followed by a phone number.")
    }
    if (t.startsWith("whatsapp ") || t.startsWith("send whatsapp ")) {
      val message =
          s.substringAfter(' ')
              .let { if (t.startsWith("send ")) it.substringAfter(' ') else it }
              .trim()
      return if (message.isBlank()) Action.Help("Enter a message.") else Action.Share(message)
    }
    val timeHelp =
        Action.Help("Use alarm 6:30 am or timer 10 minutes. Select a specific day in Clock.")
    Regex(
            """(?:(?:set (?:an? )?alarm|alarm|wake me up)(?: at| for)?|అలారం) (\d{1,2})(?::(\d{2}))?\s*([ap]\.?m\.?)?""")
        .matchEntire(t)
        ?.let {
          val h = it.groupValues[1].toInt()
          val m = it.groupValues[2].toIntOrNull() ?: 0
          val suffix = it.groupValues[3]
          if (m > 59 || if (suffix.isEmpty()) h > 23 else h !in 1..12) return timeHelp
          return Action.Alarm(
              if (suffix.isEmpty()) h else h % 12 + if (suffix.startsWith("p")) 12 else 0,
              m,
          )
        }
    Regex("""(?:set (?:a )?)?timer(?: for)? (\d{1,4}) (?:minutes?|mins?|నిమిషాలు)""")
        .matchEntire(t)
        ?.let {
          val minutes = it.groupValues[1].toInt()
          return if (minutes in 1..1440) Action.Timer(minutes) else timeHelp
        }
    if (listOf("alarm", "timer", "wake me up", "అలారం").any { t.contains(it) }) return timeHelp
    val example = Action.Help("Try: spent 450 on groceries, or expense 120 travel.")
    Regex(
            """(?:(?:today |i )?(?:spent |expense |ఖర్చు ))?(?:₹|rs\.? ?)?(\d+(?:\.\d+)?) (?:on )?(\S+)(?: ki spend chesa| కి ఖర్చు చేశాను)?""")
        .matchEntire(t.removePrefix("today "))
        ?.let {
          val cat =
              groups[it.groupValues[2]]
                  ?: return if (t.contains("spent") || t.contains("expense")) example else null
          return Action.Expense(Ledger.parse(it.groupValues[1]) ?: return example, cat)
        }
    if (listOf("expense", "spent ", "spend chesa", "ఖర్చు").any { t.contains(it) }) return example
    return null
  }
}

object Guardian {
  fun assess(message: String): String {
    val s = message.lowercase()
    val flags = mutableListOf<String>()
    fun has(vararg terms: String) = terms.any { s.contains(it) }
    val secret =
        has("otp", "one time password", "upi pin", "cvv", "password", "ఓటీపీ", "పిన్", "ओटीपी")
    val link = has("http://", "https://", "www.", "bit.ly", "upi://")
    val urgency = has("urgent", "immediately", "blocked", "suspend", "expires", "వెంటనే", "तुरंत")
    val bait = has("lottery", "prize", "cashback", "refund", "kyc", "reward", "బహుమతి")
    val install = has(".apk", "screen share", "remote access")
    val fee =
        has(
            "registration fee",
            "pay first",
            "processing fee",
            "security deposit",
            "upfront fee",
            "advance payment")
    val returns =
        has("guaranteed profit", "double your money", "risk free returns", "guaranteed returns")
    if (returns) flags.add("Promises investment returns")
    if (fee && has("loan", "job", "interview", "recruitment", "offer letter"))
        flags.add("Upfront payment requested for work or credit")
    if (has("customer care", "helpline", "support agent") && (secret || install || link))
        flags.add("Unverified support request")
    if (secret) flags.add("Mentions a private code or credential")
    if (link) flags.add("Contains a link or payment request")
    if (urgency) flags.add("Creates time pressure")
    if (bait) flags.add("Uses a reward or verification request")
    if (install) flags.add("Suggests installation or remote access")
    val risk =
        when {
          install ||
              returns ||
              flags.any { it.startsWith("Upfront") } ||
              (secret && (link || urgency || has("share", "send", "enter"))) ||
              (link && bait && urgency) -> "High risk"
          flags.isNotEmpty() -> "Caution"
          else -> "No matching warning signs"
        }
    return risk +
        "\n\n" +
        flags.joinToString("\n") +
        "\n\nLocal text check only. It cannot verify the sender. Use the official app to check independently. Never share private codes."
  }
}
