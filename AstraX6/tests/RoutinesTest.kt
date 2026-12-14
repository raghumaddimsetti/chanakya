package ai.chanakya.astra

fun main() {
    val shortcuts = mapOf("exam time" to 1, "emergency" to 3, "bad" to 99)
    check(Routines.find(" Exam   TIME! ", shortcuts) == 1)
    check(Routines.find("emergency", shortcuts) == 5)
    check(Routines.find("శుభోదయం", shortcuts) == 0)
    check(Routines.find("bad", shortcuts) == null)
    check(Routines.find("missing", shortcuts) == null)
    check(!Routines.valid("call 1234"))
    check(!Routines.valid("stop listening"))
    check(Routines.valid("exam time"))
    check(Mentor.weakest(setOf(1,5,2,9)) == 1)
    check(Mentor.weakest(emptySet()) == null)
    check(Mentor.extremes("Always check only facts. Not a waterfall.") == listOf("always","only"))
    check(Mentor.extremes("ఇది మాత్రమే") == listOf("మాత్రమే"))
    var state = Review(0, 100)
    for (interval in listOf(1,3,7,14,14)) {
        val day = state.due
        state = state.next(true,day)
        check(state.due == day + interval)
    }
    check(state.next(false,300) == Review(0,301))
    println("18 routine and mentor checks passed")
}
