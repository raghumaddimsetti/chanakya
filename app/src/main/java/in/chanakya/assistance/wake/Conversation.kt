package `in`.chanakya.assistance.wake

fun retryLanguage(language:String,error:Int):String? =
    if(language=="te-IN" && error in 12..13) "en-IN" else null

class Conversation<T> {
    private val turns=ArrayDeque<T>()
    fun remember(question:T,answer:T) {
        turns.addLast(question)
        turns.addLast(answer)
        while(turns.size>6) turns.removeFirst()
    }
    fun snapshot()=turns.toList()
}

fun responseRoute(local:Route,mood:String):Route {
    if(local!=Route.TALK && local!=Route.CALM) return local
    return when(mood) {
        "SCAM","DANGER" -> Route.SCAM
        "ANGRY","SAD" -> Route.CALM
        "HAPPY","NORMAL" -> Route.TALK
        else -> local
    }
}
