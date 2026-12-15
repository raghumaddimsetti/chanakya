package ai.chanakya.astra
import java.util.Locale
object Commands {
 private val wake=Regex("^(?:(?:hey|హే|హాయ్)\\s+)?(?:chanaka|chanakaa|చాణక|చానక|చాణకా|చానకా|chanakya|chanakaya|చాణక్య|చాణక్యా|చానక్య|చానక్యా|చాణక్యుడు|चाणक्य|chanakyaa|chanakyaah)(?=$|[\\s,!.?])[,!.?\\s]*",RegexOption.IGNORE_CASE)
 fun activation(text:String):String? { val s=text.trim(); val m=wake.find(s)?:return null; return s.substring(m.range.last+1).trim() }
 fun normalize(text:String)=text.trim().trimEnd('?', '.', '!').lowercase(Locale.ROOT)
 fun stop(text:String)=normalize(text) in setOf("stop listening","stop microphone","వినడం ఆపు","మైక్ ఆపు","mic off chey","सुनना बंद करो")
 fun sleep(text:String)=normalize(text) in setOf("goodbye","go to sleep","standby")
}
