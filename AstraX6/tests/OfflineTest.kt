package ai.chanakya.astra
fun main(){check(Offline.task("add task study")=="study");check(Offline.task("పని జోడించు చదువు")=="చదువు");check(Offline.task("काम जोड़ो पढ़ाई")=="पढ़ाई");check(Offline.task("add task ")==null);check(Offline.list("List tasks!"));check(Offline.time("సమయం ఎంత?"));check(Offline.date("आज की तारीख"));check(Offline.note("remember milk")=="milk");check(Offline.recall("recall notes"));check(!Offline.recall("random"));check(Offline.time("Ippudu time entha?"))
check(Offline.date("ivala date enti"))
check(Offline.task("task add chay Study")=="Study")
check(Offline.note("gurthupettuko milk")=="milk")
check(Calculator.solve(Offline.expression("10 − 4"))=="6")
println("15 offline assertions passed")}
