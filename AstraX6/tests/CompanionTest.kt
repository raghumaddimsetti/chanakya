package ai.chanakya.astra
fun main(){
    check(CompanionTools.suggest("నాకు బాధగా ఉంది")==1)
    check(CompanionTools.suggest("I feel stressed")==0)
    check(CompanionTools.suggest("I'm not sad")==null)
    check(CompanionTools.suggest("sad and happy")==null)
    check(CompanionTools.suggest("నేను సంతోషంగా ఉన్నాను")==3)
    check(CompanionTools.suggest("kopam")==2)
    check(CompanionTools.suggest("tired")==4)
    check(CompanionTools.steps("- Plan\n- Build\n- Build\n")==listOf("Plan","Build"))
    check(CompanionTools.outline("Garden").size==5)
    check(CompanionTools.report("Garden",listOf("Plant" to true),"Today").contains("[x] Plant"))
    check(Routines.find("Check my calls",emptyMap())==9)
    check(Routines.find("Check my messages",emptyMap())==10)
    check(Routines.find("My projects",emptyMap())==11)
    check(Routines.find("Mood check",emptyMap())==12)
    println("14 companion checks passed")
}
