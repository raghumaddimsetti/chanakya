package ai.chanakya.astra

fun main() {
    val dad = "Dad" to "+91 90000 00001"
    val other = "Father" to "9000000002"
    check(Smart.parse("Call Dad")?.who == "nanna")
    check(Smart.parse("నాన్నకి కాల్ చేయి")?.who == "nanna")
    check(Smart.parse("Dad ki call chay")?.kind == "Call")
    check(VoiceCalls.unique("nanna", listOf(dad))?.number == "+919000000001")
    check(VoiceCalls.unique("dad", listOf(dad,other)) == null)
    check(VoiceCalls.unique("dad", listOf("Dad office" to other.second)) == null)
    check(VoiceCalls.unique("dad", listOf(dad,dad))?.name == "Dad")
    check(VoiceCalls.unique("nanna", listOf("నాన్న" to other.second))?.name == "నాన్న")
    check(VoiceCalls.number("112") == null)
    check(VoiceCalls.number("*123#") == null)
    check(VoiceCalls.approved("అవును",500,false))
    check(VoiceCalls.approved("Yes!",800,false))
    check(!VoiceCalls.approved("Yes",16000,false))
    check(!VoiceCalls.approved("yes",500,true))
    check(!VoiceCalls.approved("no",500,false))
    check(!VoiceCalls.approved("yes don't call",500,false))
    check(!VoiceCalls.approved("వద్దు",500,false))
    check(!VoiceCalls.approved("",500,false))
    println("18 contact matching and spoken approval checks passed")
}
