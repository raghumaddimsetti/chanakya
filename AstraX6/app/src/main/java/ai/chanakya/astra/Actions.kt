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
          "ఆహారం" to "Food",
          "ప్రయాణం" to "Travel",
          "చదువు" to "Study",
          "బిల్లులు" to "Bills",
          "travel" to "Travel",
          "study" to "Study",
          "bills" to "Bills",
          "shopping" to "Shopping",
          "other" to "Other",
      )

  fun parse(raw: String): Action? {
    val s = raw.trim().trimEnd('?', '!').trim()
    Guardian.command(raw)?.let { return it }
    val t = s.lowercase().removeSuffix(".").replace(Regex("""\s+"""), " ")
        .replace(Regex("[౦-౯०-९]")) { it.value[0].digitToInt().toString() }
    if (t in setOf("ఈ నెల ఖర్చు ఎంత", "ఈ నెల ఖర్చులు ఎంత", "ఈ నెల ఖర్చులు చూపించు",
            "ee nela kharchu entha", "this month expenses", "monthly expenses",
            "this month food spending entha", "how much did i spend this month"))
        return Action.Smart("ExpenseSummary")
    val nativeApps = mapOf("యూట్యూబ్" to "youtube", "వాట్సాప్" to "whatsapp",
        "మ్యాప్స్" to "maps", "క్రోమ్" to "chrome", "జీమెయిల్" to "gmail")
    Regex("""(\S+) (?:open|ఓపెన్) (?:chey|chay|చేయి|చెయ్)""").matchEntire(t)?.let {
      val name = nativeApps[it.groupValues[1]] ?: it.groupValues[1]
      apps[name]?.let { pkg -> return Action.Launch(name, pkg) }
    }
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
    Regex("""(?:(ఉదయం|సాయంత్రం|morning|evening) )?(\d{1,2})(?::(\d{2}))? *(am|pm)? *(?:కి|కు|ki|ku)? *(?:అలారం|alarm) (?:పెట్టు|సెట్ చేయి|pettu|set chey|set chay)""")
        .matchEntire(t)?.let {
          val (part, hour, minute, suffix) = it.destructured
          val period = when (part) {
            "ఉదయం", "morning" -> "am"
            "సాయంత్రం", "evening" -> "pm"
            else -> suffix
          }
          if (period.isBlank() && hour.toInt() in 1..12 || suffix.isNotBlank() && period != suffix)
              return timeHelp
          return parse("alarm $hour:" + minute.ifBlank { "00" } + period)
        }
    Regex("""(\d{1,4}) (?:నిమిషాల|నిమిషాలు|minutes?|mins?) (?:టైమర్|timer) (?:పెట్టు|సెట్ చేయి|pettu|set chey|set chay)""")
        .matchEntire(t)?.let { return parse("timer " + it.groupValues[1] + " minutes") }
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
    if (listOf("alarm", "timer", "wake me up", "అలారం", "టైమర్").any { t.contains(it) }) return timeHelp
    val example = Action.Help("Try: spent 450 on groceries, or expense 120 travel.")
    val entry = t.removePrefix("ఈరోజు ").removePrefix("ఈ రోజు ").removePrefix("today ")
    Regex("""(\S+?) *(?:కి|కు|ki|ku) ₹? *(\d+(?:\.\d+)?) *(?:రూపాయలు )?(?:ఖర్చు చేశాను|ఖర్చు చేసాను|spend chesa|spend chesanu)""")
        .matchEntire(entry)?.let {
          val category = groups[it.groupValues[1]] ?: return example
          return Action.Expense(Ledger.parse(it.groupValues[2]) ?: return example, category)
        }
    Regex("""₹? *(\d+(?:\.\d+)?) *(?:రూపాయలు )?(\S+?) *(?:కి|కు|ki|ku) (?:ఖర్చు చేశాను|ఖర్చు చేసాను|spend chesa|spend chesanu)""")
        .matchEntire(entry)?.let {
          val category = groups[it.groupValues[2]] ?: return example
          return Action.Expense(Ledger.parse(it.groupValues[1]) ?: return example, category)
        }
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
  fun command(text: String): Action.Smart? {
    val line = text.trim()
    val match = Regex("""^(?:check scam|scam check|guardian check|స్కామ్ చెక్|మోసం చెక్)(?:\s*[:：]\s*|\s+|$)""",
        RegexOption.IGNORE_CASE).find(line) ?: return null
    return Action.Smart("GuardianCheck", body = line.substring(match.range.last + 1).trim())
  }

  fun assess(message: String, language: String = "en-IN"): String {
    val s = java.text.Normalizer.normalize(message, java.text.Normalizer.Form.NFKC)
        .lowercase().replace(Regex("[\\u200B-\\u200D\\uFEFF]"), "")
        .replace(Regex("""\s+"""), " ").trim()
        .replace(Regex("""\bo[ .-]*t[ .-]*p\b"""), "otp")
    val flags = mutableListOf<String>()
    fun has(vararg terms: String) = terms.any { s.contains(it) }
    val secret =
        has("otp", "one time password", "upi pin", "cvv", "password", "ఓటీపీ", "పిన్", "ओटीपी")
    val transfer = has("scan qr", "scan the qr", "qr code", "క్యూఆర్", "qr స్కాన్") &&
        has("receive money", "receive a refund", "collect money", "డబ్బు పొంద", "డబ్బులు రావ", "cashback")
    val coercion = has("digital arrest", "డిజిటల్ అరెస్ట్") &&
        has("transfer", "pay now", "డబ్బు పంప", "upi")
    val link = has("http://", "https://", "www.", "bit.ly", "upi://")
    val urgency = has("urgent", "immediately", "blocked", "suspend", "expires", "వెంటనే", "तुरंत")
    val bait = has("lottery", "prize", "cashback", "refund", "kyc", "reward", "బహుమతి")
    val install = has(".apk", "screen share", "remote access")
    val fee =
        has(
            "రిజిస్ట్రేషన్ ఫీజు", "ముందుగా డబ్బు", "registration fee",
            "pay first",
            "processing fee",
            "security deposit",
            "upfront fee",
            "advance payment")
    val returns =
        has("guaranteed profit", "double your money", "risk free returns", "guaranteed returns")
    if (returns) flags.add("Promises investment returns")
    if (transfer) flags.add("Asks for a QR scan to receive money")
    if (coercion) flags.add("Threatens arrest and demands money")
    if (fee && has("ఉద్యోగం", "ఇంటర్వ్యూ", "లోన్", "loan", "job", "interview", "recruitment", "offer letter"))
        flags.add("Upfront payment requested for work or credit")
    if (has("customer care", "helpline", "support agent") && (secret || install || link))
        flags.add("Unverified support request")
    if (secret) flags.add("Mentions a private code or credential")
    if (link) flags.add("Contains a link or payment request")
    if (urgency) flags.add("Creates time pressure")
    if (bait) flags.add("Uses a reward or verification request")
    if (install) flags.add("Suggests installation or remote access")
    val reminder = Regex("""(?:never|do not|don't) share (?:your |the )?otp(?: with anyone)?[.!]?""").matches(s)
    val asks = has("share", "send", "enter", "tell me", "చెప్ప", "పంప", "షేర్", "cheppu", "pampu", "बताओ", "भेज")
    val risk =
        when {
          transfer || coercion || install ||
              returns ||
              flags.any { it.startsWith("Upfront") } ||
              (secret && (link || urgency || (asks && !reminder))) ||
              (link && bait && urgency) -> "High risk"
          flags.isNotEmpty() -> "Caution"
          else -> "No matching warning signs"
        }
    if (language == "te-IN") {
      val label = when (risk) {
        "High risk" -> "అధిక ప్రమాదం"
        "Caution" -> "జాగ్రత్త"
        else -> "తెలిసిన హెచ్చరికలు కనిపించలేదు"
      }
      val reasons = listOfNotNull(
          if (secret) "రహస్య కోడ్ లేదా పాస్‌వర్డ్ ప్రస్తావన ఉంది." else null,
          if (link) "లింక్ లేదా చెల్లింపు అభ్యర్థన ఉంది." else null,
          if (urgency) "వెంటనే స్పందించమని ఒత్తిడి ఉంది." else null,
          if (transfer) "డబ్బు పొందడానికి QR స్కాన్ చేయమంటున్నారు." else null,
          if (coercion) "అరెస్టు పేరుతో డబ్బు అడుగుతున్నారు." else null,
          if (flags.any { it.startsWith("Upfront") }) "ముందుగా ఫీజు అడుగుతున్నారు." else null,
          if (returns || bait) "లాభం, బహుమతి లేదా ధృవీకరణ ప్రస్తావన ఉంది." else null,
          if (install) "యాప్ ఇన్‌స్టాల్ లేదా స్క్రీన్ షేరింగ్ ప్రస్తావన ఉంది." else null)
      return (listOf(label) + reasons + "ఇది ఫోన్‌లో చేసే ప్రాథమిక తనిఖీ మాత్రమే. పంపిన వ్యక్తిని నిర్ధారించదు. అధికారిక యాప్‌లో పరిశీలించండి. OTP లేదా PIN పంచుకోవద్దు.").joinToString("\n\n")
    }
    return risk +
        "\n\n" +
        flags.joinToString("\n") +
        "\n\nLocal text check only. It cannot verify the sender. Use the official app to check independently. Never share private codes."
  }
}
