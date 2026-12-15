package `in`.chanakya.assistance.wake

data class VoiceAction(val kind:String,val target:String,val body:String="")

object VoiceCommands {
    // Every token is present in the pinned Vosk Indian English vocabulary.
    val phrases=listOf("chana kaya","chana kia","cha na kaya","cha na kia",
        "chana ka ya","cha na ka ya","china kaya","china kia","china ka ya","chan a kaya")
    fun wake(text:String):Boolean {
        val normalized=text.trim().lowercase()
        return normalized in phrases || normalized in setOf("chanakya","chanakaya","hey chanakaya","hey chanakya")
    }
    fun confirmed(text:String)=text.trim().trimEnd('.','!').lowercase() in
        setOf("confirm","yes confirm","confirm cheyi","కన్ఫర్మ్","అవును","నిర్ధారించు")
    fun parse(raw:String):VoiceAction? {
        val text=raw.trim().trimEnd('.').replace(Regex("""\s+""")," ")
        fun match(pattern:String)=Regex(pattern,RegexOption.IGNORE_CASE).matchEntire(text)?.groupValues
        match("""(?:whats\s?app|వాట్సాప్|వాట్సాప్‌లో)(?: to)? (.+?) (?:saying|message|అని|మెసేజ్) (.+)""")
            ?.let { return VoiceAction("wa",it[1],it[2]) }
        match("""(?:call|phone|కాల్) (.+)""")?.let { return VoiceAction("call",it[1]) }
        match("""(.+?) (?:ki |కు |కి )?(?:call cheyi|call chey|కాల్ చేయి|కాల్ చెయ్యి)""")?.let { return VoiceAction("call",it[1]) }
        match("""(?:play|youtube|ప్లే|యూట్యూబ్) (.+?)(?: on youtube)?""")?.let { return VoiceAction("video",it[1]) }
        match("""(?:search(?: for)?|google|chrome|వెతుకు|సెర్చ్) (.+?)(?: on chrome)?""")?.let { return VoiceAction("web",it[1]) }
        return null
    }
}
