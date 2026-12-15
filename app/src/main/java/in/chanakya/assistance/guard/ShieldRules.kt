package `in`.chanakya.assistance.guard

import java.text.Normalizer

object ShieldRules {
    private val mobile = Regex("[6-9][0-9]{9}")
    private val topic = Regex("""(?i)\b(?:bank(?:ing|s)?|k[ .-]*y[ .-]*c|electricity|lottery)\b|బ్యాంక|కేవైసీ|విద్యుత్|లాటరీ""")
    private val shortUrl = Regex("""(?i)(?<![\w.-])(?:www\.)?(?:bit\.ly|tinyurl\.com|t\.co|goo\.gl|is\.gd|rb\.gy|cutt\.ly|shorturl\.at|tiny\.cc|ow\.ly|rebrand\.ly|buff\.ly|lnkd\.in|s\.id)(?=[/?#]|$|[\s,!)])""")
    val phrases = listOf("o t p","oh tee pea","one time password","c v v","see vee vee","pin","police","digital arrest","bank block","bank blocked")
    private val call = Regex("""(?i)\b(?:o[ .-]*t[ .-]*p|oh tee pea|one time password|c[ .-]*v[ .-]*v|see vee vee|pin|police|digital arrest|bank block(?:ed)?)\b|ఓటీపీ|ఓటిపి|సీవీవీ|పిన్|పోలీస|డిజిటల్ అరెస్ట్|బ్యాంక్ బ్లాక్""")
    fun number(raw:String):String? {
        val n=raw.trim().replace(Regex("""[\s().-]"""),"")
        if(!n.matches(Regex("""\+?[0-9]{7,15}"""))) return null
        return when {
            n.startsWith("+91") && n.length==13 -> n.drop(3)
            n.startsWith("91") && n.length==12 -> n.drop(2)
            n.startsWith("0") && n.length==11 -> n.drop(1)
            else -> n
        }
    }
    fun spam(raw:String,known:Boolean,listed:(String)->Boolean):Boolean {
        if(known) return false
        val n=number(raw) ?: return false
        return n.startsWith("140") || listed(n)
    }
    fun fake(sender:String,body:String):Boolean {
        if(!mobile.matches(number(sender) ?: return false)) return false
        val text=Normalizer.normalize(body,Normalizer.Form.NFKC).replace(Regex("[\\u200B-\\u200D\\uFEFF]"),"")
        return topic.containsMatchIn(text) || shortUrl.containsMatchIn(text)
    }
    fun danger(text:String)=call.containsMatchIn(text)
}
