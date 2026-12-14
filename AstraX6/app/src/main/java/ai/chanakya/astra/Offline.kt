package ai.chanakya.astra
object Offline {
 fun task(text:String):String? {val s=text.trim();for(p in listOf("add task ","పని జోడించు ","काम जोड़ो "))if(s.startsWith(p,true))return s.substring(p.length).trim().takeIf{it.isNotEmpty()};return null}
 fun list(text:String)=Commands.normalize(text) in setOf("list tasks","పనులు చూపించు","काम दिखाओ")
 fun time(text:String)=Commands.normalize(text) in setOf("what time is it","time","సమయం ఎంత","कितने बजे हैं")
 fun date(text:String)=Commands.normalize(text) in setOf("what is today's date","date","ఈరోజు తేదీ","आज की तारीख")
 fun note(text:String):String? {val s=text.trim();for(p in listOf("remember ","గుర్తుంచుకో ","याद रखो "))if(s.startsWith(p,true))return s.substring(p.length).trim().takeIf{it.isNotEmpty()};return null}
 fun recall(text:String)=Commands.normalize(text) in setOf("recall notes","గమనికలు చెప్పు","यादें बताओ")
}
