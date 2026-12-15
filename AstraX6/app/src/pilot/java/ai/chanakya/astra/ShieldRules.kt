package ai.chanakya.astra

object ShieldRules {
    fun national(raw: String): String? {
        val n = raw.replace(Regex("""[\s().-]"""), "")
        return when {
            n.matches(Regex("""(?:\+91|0091|91|0)?[0-9]{10}""")) -> n.takeLast(10)
            else -> null
        }
    }
    fun spam(number: String, saved: Boolean, listed: Boolean) =
        !saved && national(number)?.let { it.startsWith("140") || listed } == true

    private val lure = Regex("""(?i)\b(?:bank(?:ing)?|e[ -]?kyc|k[ .-]?y[ .-]?c|electricity|lottery)\b|బ్యాంక్|విద్యుత్|లాటరీ|बैंक|बिजली|लॉटरी""")
    private val short = Regex("""(?i)(?<![a-z0-9_.@-])(?:https?://)?(?:www\.)?(?:bit\.ly|tinyurl\.com|t\.co|goo\.gl|is\.gd|cutt\.ly|rb\.gy|shorturl\.at|tiny\.cc|ow\.ly|rebrand\.ly)(?=/|\s|$|[!?,])""")
    private val link = Regex("""(?i)https?://|www\.|\b[a-z0-9-]+\.(?:com|in|net|org|xyz|top|info)\b""")
    enum class Risk { NONE, SUSPECTED_FAKE, SUSPECTED_FAKE_LINK }
    fun sms(sender: String, body: String): Risk {
        if ((national(sender)?.first() ?: return Risk.NONE) !in '6'..'9') return Risk.NONE
        val text = body.replace(Regex("[\u200B-\u200D\uFEFF]"),"")
        if (short.containsMatchIn(text)) return Risk.SUSPECTED_FAKE_LINK
        if (!lure.containsMatchIn(text)) return Risk.NONE
        return if (link.containsMatchIn(text)) Risk.SUSPECTED_FAKE_LINK else Risk.SUSPECTED_FAKE
    }

    val phrases = listOf("o t p","oh t p","oh tee pea","one time password","your o t p","c v v","see vee vee",
        "pin","police","digital arrest","bank block","bank blocked",
        "what time is it","hello","good morning","thank you","tell me your","please give me your",
        "share your","card number","verify your","this is","the",
        "otp","o teepee","oh teepee","o tee pee","oh tee pee","o t pee","oh t pee",
        "c vee vee","see v v","p i n","pee eye en")
    private val keyword = Regex("""(?i)\b(?:o[ .-]?t[ .-]?p|c[ .-]?v[ .-]?v|(?:o|oh) (?:teepee|(?:t|tee) (?:p|pea|pee))|(?:c|see) (?:v|vee) (?:v|vee)|p i n|pee eye en|one time password|pin|police|digital arrest|bank block(?:ed)?)\b""")
    fun scamSpeech(text: String) = keyword.containsMatchIn(text)
}
