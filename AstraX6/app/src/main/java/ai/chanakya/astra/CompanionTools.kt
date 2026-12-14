package ai.chanakya.astra

object CompanionTools {
    val feelings=listOf("Stressed • ఒత్తిడి","Low • బాధ","Angry • కోపం","Happy • ఆనందం","Tired • అలసట")
    val tones=listOf("calm, one manageable step at a time","warm, listen before suggesting solutions","patient, de-escalating and respectful","cheerful and encouraging","brief and gentle")
    private val cues=listOf(
        listOf("stress","anxious","worried","tension","ఒత్తిడి","భయం","కంగారు","चिंता"),
        listOf("sad","lonely","feeling low","badha","బాధ","ఒంటరి","उदास"),
        listOf("angry","frustrated","kopam","కోపం","गुस्सा"),
        listOf("happy","excited","సంతోష","ఆనంద","खुश"),
        listOf("tired","exhausted","అలస","थक")
    )
    fun suggest(text:String):Int? {
        val t=text.lowercase()
        if(listOf("not ","don't ","లేదు","కాదు","नहीं").any{it in t})return null
        return cues.indices.filter{i->cues[i].any{it in t}}.singleOrNull()
    }
    fun steps(text:String)=text.lineSequence().map{it.trim().removePrefix("- ").trim().take(240)}
        .filter{it.isNotEmpty()}.distinct().take(12).toList()
    fun outline(title:String)=listOf("Define the outcome for $title","List requirements and constraints","Build a first version","Test and correct issues","Prepare the final demo and report")
    fun report(title:String,steps:List<Pair<String,Boolean>>,notes:String)=buildString{
        appendLine("# $title")
        appendLine()
        for((task,done) in steps)appendLine("- ["+(if(done)"x" else " ")+"] "+task)
        appendLine()
        appendLine(notes)
    }
}
