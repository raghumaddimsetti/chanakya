package `in`.chanakya.assistance.wake

class SpokenStream(private val emit:(String,String)->Unit) {
    var mood=""
        private set
    private var pending=""
    private val full=StringBuilder()
    private var started=false

    fun feed(chunk:String, final:Boolean=false) {
        pending+=chunk
        if(!started) {
            val prefix=pending.substringBefore('|').trim()
            if('|' in pending && prefix.length<=10 && prefix.all { it in 'A'..'Z' }) {
                mood=prefix
                pending=pending.substringAfter('|')
            } else if(!final && pending.trim().matches(Regex("[A-Z]{0,10}"))) return
            started=true
        }
        var start=0
        pending.forEachIndexed { i,c ->
            if(c in ".!?।…\n" && !(c=='.' && pending.getOrNull(i-1)?.isDigit()==true &&
                (pending.getOrNull(i+1)?.isDigit() ?: !final))) {
                send(pending.substring(start,i+1))
                start=i+1
            }
        }
        pending=pending.substring(start)
    }
    private fun send(raw:String) {
        val line=raw.trim()
        if(line.none { it.isLetterOrDigit() }) return
        if(full.isNotEmpty()) full.append(' ')
        full.append(line)
        emit(mood,line)
    }
    fun finish():String {
        feed("",true)
        send(pending)
        check(full.isNotEmpty()) { "Empty Gemini response" }
        return full.toString()
    }
}
