package `in`.chanakya.assistance.wake

import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.view.*
import android.widget.*
import `in`.chanakya.assistance.MainActivity
import `in`.chanakya.assistance.life.RecorderActivity
import `in`.chanakya.assistance.vision.VisionActivity

class WakeScreen:Activity() {
    private lateinit var panel:LinearLayout
    private var routed=-1
    private var narrator:android.speech.tts.TextToSpeech?=null
    private var localRoute=Route.TALK
    private var localText=""
    private val locked get()=getSystemService(KeyguardManager::class.java).isKeyguardLocked
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        if(Build.VERSION.SDK_INT>=27) { setShowWhenLocked(true);setTurnScreenOn(true) }
        else window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER;setPadding(28,40,28,40) }
        setContentView(ScrollView(this).apply {isFillViewport=true;addView(panel)})
        localRoute=Route.values().firstOrNull { it.name==intent.getStringExtra("route") } ?: Route.TALK
        localText=intent.getStringExtra("reply").orEmpty()
        intent.getStringExtra("question")?.let { words ->
            if(state==null) java.util.concurrent.Executors.newSingleThreadExecutor().apply {
                execute {
                    val answer=runCatching { Brain.reply(applicationContext,words) }
                    runOnUiThread {
                        if(!isDestroyed && !isFinishing) {
                            localText=answer.getOrNull()?.text ?: (localText+"\n"+answer.exceptionOrNull()?.message)
                            refresh()
                            if(!locked && answer.isSuccess) narrator?.speak(localText,android.speech.tts.TextToSpeech.QUEUE_ADD,null,"details")
                        }
                    }
                }
                shutdown()
            }
        }
        if(localText.isNotBlank() && intent.hasExtra("route")) {
            narrator=android.speech.tts.TextToSpeech(this) { code ->
                if(!isDestroyed && !locked && code==android.speech.tts.TextToSpeech.SUCCESS && narrator?.let(`in`.chanakya.assistance.voice.TeluguVoice::configureSpeech)==true)
                    narrator?.apply { toneFor(localRoute) }?.speak(localText.take(3500),android.speech.tts.TextToSpeech.QUEUE_FLUSH,null,"calm")
            }
        }
        refresh()
    }
    override fun onPause(){ narrator?.stop();super.onPause() }
    override fun onDestroy(){ narrator?.shutdown();super.onDestroy() }
    override fun onResume(){super.onResume(); refresh();if(ChanakyaWakeService.instance?.complete==true) dispatch()}
    private fun button(s:String,f:()->Unit){ panel.addView(Button(this).apply {text=s;isAllCaps=false;setOnClickListener { f() }}) }
    private fun dial(n:String?) {
        if(n.isNullOrBlank()) { Toast.makeText(this,"Save a trusted contact in My Circle.",Toast.LENGTH_LONG).show();return }
        runCatching { startActivity(Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",n,null))) }
    }
    private fun open(route:Route,s:ChanakyaWakeService?) {
        if(locked) { getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this,object:KeyguardManager.KeyguardDismissCallback(){
            override fun onDismissSucceeded(){ if(!isFinishing) open(route,s) }
        });return }
        when(route) {
            Route.RECORD -> startActivity(Intent(this,RecorderActivity::class.java))
            Route.CROP,Route.VISION -> startActivity(Intent(this,VisionActivity::class.java).putExtra("capture",if(route==Route.CROP) "CROP" else "SCENE"))
            Route.CRISIS -> { WakeApp.pendingCrisis=s?.transcript ?: "ఆత్మహత్య";startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)) }
            else -> return
        }
        finish()
    }
    fun dispatch() {
        val s=ChanakyaWakeService.instance ?: return
        if(!locked && routed!=s.sequence && s.destination in listOf(Route.RECORD,Route.CROP,Route.VISION,Route.CRISIS)) {
            routed=s.sequence; open(s.destination,s)
        }
    }
    fun refresh() {
        if(!::panel.isInitialized) return
        val service=if(intent.hasExtra("route")) null else ChanakyaWakeService.instance
        val route=service?.destination ?: localRoute
        panel.removeAllViews()
        panel.setBackgroundColor(when(route){Route.SCAM->0xff871d28.toInt();Route.CALM,Route.CRISIS->0xff075955.toInt();else->0xff152837.toInt()})
        val title=when(route){Route.SCAM->"Scam Alert • జాగ్రత్త";Route.CALM,Route.CRISIS->"Calm • మీకు తోడుగా";else->"Chanakya Voice"}
        panel.addView(TextView(this).apply {text=title;textSize=28f;setTextColor(Color.WHITE)})
        panel.addView(TextView(this).apply {text=if(locked) "Unlock to view personal details" else service?.message ?: localText;textSize=21f;setTextColor(Color.WHITE)})
        when(route) {
            Route.SCAM->button("Cyber Crime • 1930"){dial("1930")}
            Route.CRISIS->{button("Tele-MANAS • 14416"){dial("14416")};button("Open crisis support"){open(route,service)}}
            Route.CALM->button("Call trusted contact"){if(!locked) dial(getSharedPreferences("guardian",0).getString("contact",null)) else Toast.makeText(this,"Unlock to call family",Toast.LENGTH_LONG).show()}
            Route.RECORD,Route.CROP,Route.VISION->button("Continue • కొనసాగించండి"){open(route,service)}
            else->Unit
        }
        button("Close"){finish()}
    }
}
