package ai.chanakya.astra

internal object VoiceControl {
    val sounds = listOf("chana kaya","chana ka ya","cha na ka ya","cha na kaya","chana ka yeah")
    fun wake(text: String) = text.trim().removePrefix("[unk] ") in sounds || Commands.activation(text) == ""
    sealed interface Request
    data class Contact(val who: String, val message: String? = null) : Request
    data class Query(val text: String, val youtube: Boolean, val play: Boolean) : Request

    private val call = Regex("""(?:call|phone|కాల్)\s+(.+)""", RegexOption.IGNORE_CASE)
    private val suffix = Regex("""(.+?)\s+(?:(?:ki|కు|కి)\s+)?(?:call|కాల్)\s*(?:chey|cheyyi|చేయి|చెయ్)?""", RegexOption.IGNORE_CASE)
    private val chat = Regex("""(?:whatsapp|whats app|వాట్సాప్)\s+(.+?)\s+(?:message|saying|అని|మెసేజ్)\s+(.+)""", RegexOption.IGNORE_CASE)
    private val search = Regex("""(youtube|play|chrome|search|యూట్యూబ్|ప్లే|సెర్చ్)\s+(.+)""", RegexOption.IGNORE_CASE)
    fun parse(value: String): Request? {
        val text = value.trim()
        if (text.length !in 1..400 || text.any { it.isISOControl() }) return null
        chat.matchEntire(text)?.let { return Contact(it.groupValues[1], it.groupValues[2]) }
        (call.matchEntire(text) ?: suffix.matchEntire(text))?.let { return Contact(it.groupValues[1]) }
        search.matchEntire(text)?.let {
            val verb = it.groupValues[1].lowercase()
            val play = verb in listOf("play","ప్లే")
            return Query(it.groupValues[2].replace(Regex("(?i) on youtube$"), ""),
                play || verb in listOf("youtube","యూట్యూబ్"), play)
        }
        return null
    }
    private val aiPrefix = Regex("""^(?:ask gemini|gemini|జెమిని)[ ,:]+(.+)$""",RegexOption.IGNORE_CASE)
    fun aiQuestion(raw:String):String? = aiPrefix.matchEntire(raw.trim())?.groupValues?.get(1)
        ?.trim()?.takeIf { it.length in 1..400 && !it.any(Char::isISOControl) }

    fun sendYes(reply: String) = Commands.normalize(reply) in setOf(
        "yes send", "send now", "send it", "avunu pampu", "అవును పంపు", "పంపు")
}
