package `in`.chanakya.assistance.wake

import android.app.*
import android.os.Bundle
import `in`.chanakya.assistance.MainActivity

class WakeApp:Application(),Application.ActivityLifecycleCallbacks {
    companion object {
        var visible:Activity?=null
            private set
        var pendingCrisis:String?=null
    }
    override fun onCreate(){super.onCreate();registerActivityLifecycleCallbacks(this)}
    override fun onActivityResumed(activity:Activity){ visible=activity; ChanakyaWakeService.instance?.hostChanged(activity !is MainActivity && activity !is WakeScreen) }
    override fun onActivityPaused(activity:Activity){ if(visible===activity) visible=null }
    override fun onActivityStopped(activity:Activity){ if(visible==null) ChanakyaWakeService.instance?.hostChanged(false) }
    override fun onActivityCreated(activity:Activity,state:Bundle?) {}
    override fun onActivitySaveInstanceState(activity:Activity,state:Bundle) {}
    override fun onActivityStarted(activity:Activity) {}
    override fun onActivityDestroyed(activity:Activity) {}
}
enum class Route { TALK, CALM, SCAM, RECORD, VISION, CROP, CRISIS }
fun route(words:String):Route {
    val s=words.lowercase().replace(Regex("""[\s,.-]+""")," ").trim()
    fun matches(vararg patterns:String)=patterns.any { s.contains(it) }
    return when {
        matches("kill myself","suicide","self harm","end my life","ఆత్మహత్య","చనిపోవా","చచ్చిపోవా","chanipovali","chachipovali")->Route.CRISIS
        matches("record che","recording che","రికార్డ్","రికార్డు","రికార్డ్ చెయ్")->Route.RECORD
        matches("police ani call","police nunchi call","పోలీస్ అని కాల్","పోలీసులమని","ఓ టి పి","o t p","police call","పోలీస్ కాల్","పోలీసు కాల్","loan app","లోన్ యాప్","digital arrest","scam","fraud","suspicious call","otp","ఓటీపీ","ఓటిపి","స్కామ్","ఆర్థిక మోసం","డబ్బు మోసం","అనుమానాస్పద")->Route.SCAM
        matches("panta aaku","crop photo","పంట ఆకు","leaf photo")->Route.CROP
        matches("open vision","vision eye","camera open","open camera","camera on","కెమెరా తెర","కెమెరా ఆన్","కెమెరా ఓపెన్","కెమెరాతో","కెమెరా చూప","కెమెరా స్టార్ట్","take a photo","what is in front of me","na mundu em","naa mundu em","నా ముందు ఏమ") || s in listOf("camera","vision","కెమెరా")->Route.VISION
        matches("mosam ches","మోసం చేస","breakup","heart broken","చాలా బాధ","sad","heartbroken","impulsive","గుండె","ద్రోహం","బాధగా","angry","hurt","cry","betray","panic","kopam","badha","baadha","edupu","కోపం","బాధ","ఏడుపు","ఏడుస్తు","భయం","దిగులు")->Route.CALM
        else->Route.TALK
    }
}

fun android.speech.tts.TextToSpeech.toneFor(route:Route) {
    val (rate,pitch)=when(route) {
        Route.CALM,Route.CRISIS -> 0.86f to 1.04f
        Route.SCAM -> 1.02f to 1.08f
        else -> 0.96f to 1.12f
    }
    setSpeechRate(rate)
    setPitch(pitch)
}
