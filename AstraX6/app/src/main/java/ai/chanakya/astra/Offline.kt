package ai.chanakya.astra
object Offline {
 fun expression(value:String):String =
    if (value.all { it.isDigit() || it in " .,+-−×÷*/%()" })
        value.replace('×','*').replace('÷','/').replace('−','-')
    else value
 fun task(text:String):String? {val s=text.trim();for(p in listOf("add task ","పని జోడించు ","టాస్క్ జోడించు ","టాస్క్ యాడ్ చేయి ","task add chey ","task add chay ","काम जोड़ो "))if(s.startsWith(p,true))return s.substring(p.length).trim().takeIf{it.isNotEmpty()};return null}
 fun list(text:String)=Commands.normalize(text) in setOf("list tasks","పనులు చూపించు","నా పనులు చూపించు","na tasks chupinchu","काम दिखाओ")
 fun time(text:String)=Commands.normalize(text) in setOf("what time is it","time","సమయం ఎంత","టైం ఎంత","టైమ్ ఎంత","ఎన్ని గంటలు","ఇప్పుడు సమయం ఎంత","ఇప్పుడు టైం ఎంత","ఇప్పుడు టైమ్ ఎంత","time entha","ippudu time entha","time enta","ippudu time enta","time ఎంత","what is the time","tell me the time","कितने बजे हैं")
 fun date(text:String)=Commands.normalize(text) in setOf("what is today's date","date","ఈరోజు తేదీ","ఈ రోజు తేదీ","ఈరోజు తేదీ ఎంత","ఈరోజు డేట్ ఎంత","ivala date enti","today date","aaj ki date","what is the date","आज की तारीख")
 fun note(text:String):String? {val s=text.trim();for(p in listOf("remember ","గుర్తుంచుకో ","gurthupettuko ","याद रखो "))if(s.startsWith(p,true))return s.substring(p.length).trim().takeIf{it.isNotEmpty()};return null}
 fun recall(text:String)=Commands.normalize(text) in setOf("recall notes","గమనికలు చెప్పు","यादें बताओ")
}
