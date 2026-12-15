package ai.chanakya.astra

fun main() {
  val cases = linkedMapOf<String, () -> Boolean>(
      "wake and command" to { Commands.activation("హే చాణక్య, ఇప్పుడు టైమ్ ఎంత?") == "ఇప్పుడు టైమ్ ఎంత?" },
      "Telugu digits" to { (Actions.parse("ఉదయం ౬:౩౦ కి అలారం పెట్టు") as? Action.Alarm)?.minute == 30 },
      "evening" to { (Actions.parse("సాయంత్రం 6 కి అలారం పెట్టు") as? Action.Alarm)?.hour == 18 },
      "mixed alarm" to { (Actions.parse("6 am ki alarm pettu") as? Action.Alarm)?.hour == 6 },
      "no silent day change" to { Actions.parse("రేపు 6 కి అలారం పెట్టు") is Action.Help },
      "timer" to { (Actions.parse("25 నిమిషాల టైమర్ పెట్టు") as? Action.Timer)?.minutes == 25 },
      "zero timer" to { Actions.parse("0 నిమిషాల టైమర్ పెట్టు") is Action.Help },
      "launch" to { Actions.parse("యూట్యూబ్ ఓపెన్ చేయి") is Action.Launch },
      "expense" to { (Actions.parse("ఈరోజు కిరాణాకి ₹450 ఖర్చు చేశాను") as? Action.Expense)?.paise == 45000L },
      "summary" to { (Actions.parse("ఈ నెల ఖర్చు ఎంత?") as? Action.Smart)?.kind == "ExpenseSummary" },
      "task content preserved" to { Offline.task("టాస్క్ జోడించు Read Chapter 2") == "Read Chapter 2" },
      "Telugu OTP" to { Guardian.assess("ఓటీపీ చెప్పండి").startsWith("High risk") },
      "split OTP" to { Guardian.assess("Send O.T.P now").startsWith("High risk") },
      "job fee" to { Guardian.assess("ఉద్యోగం కోసం రిజిస్ట్రేషన్ ఫీజు చెల్లించండి").startsWith("High risk") },
      "payment" to { Guardian.assess("Scan QR to receive money").startsWith("High risk") },
      "safety reminder" to { !Guardian.assess("Never share your OTP").startsWith("High risk") },
      "normal word" to { Guardian.assess("Meet at the hotspot").startsWith("No matching") },
      "explicit scan" to { (Actions.parse("check scam: send OTP") as? Action.Smart)?.kind == "GuardianCheck" }
  )
  val failed = cases.filterValues { !it() }.keys
  check(failed.isEmpty()) { "Failed: $failed" }
  println("Passed ${cases.size} daily assistant checks")
}
