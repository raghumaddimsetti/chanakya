package ai.chanakya.astra

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import java.time.LocalDate
import java.time.LocalTime

object SafetyLog {
    private fun prefs(c: Context) = c.getSharedPreferences("safety108",0)
    fun day() = LocalDate.now().toString()
    fun count(c: Context,event: String) = prefs(c).getInt(day()+event,0)
    @Synchronized fun write(c: Context,event: String) {
        val p = prefs(c)
        val day = day()
        val line = LocalTime.now().toString().take(5)+"  ·  "+event
        val edited = p.edit().putString(day,(listOf(line)+lines(c)).take(50).joinToString("\n"))
            .putInt(day+event,p.getInt(day+event,0)+1)
        p.all.keys.filterNot { it.startsWith(day) }.forEach { edited.remove(it) }
        edited.apply()
    }
    fun lines(c: Context) = prefs(c).getString(day(),"").orEmpty().lines().filter { it.isNotBlank() }
}

object PilotHome {
    fun attach(a: Activity, parent: LinearLayout) {
        fun dp(n:Int) = (n*a.resources.displayMetrics.density).toInt()
        fun line() = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL }
        val card = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14),dp(10),dp(14),dp(10))
            background = GradientDrawable().apply {
                setColor(0xff112039.toInt()); cornerRadius = dp(22).toFloat()
                setStroke(dp(1),0xff2b4368.toInt())
            }
        }
        val top = line()
        val status = TextView(a).apply {textSize=16f; setTextColor(0xff85ebcc.toInt())}
        val toggle = Switch(a).apply {
            contentDescription="Offline voice service"
            setOnClickListener {
                isChecked=OfflineWake.active
                if (OfflineWake.active) OfflineWake.stop(a)
                else if (OfflineWake.monitoring || VoiceService.phase !in listOf(VoicePhase.OFF,VoicePhase.ERROR) || GeminiLive.status!="Idle")
                    Toast.makeText(a,"End the other voice session first",Toast.LENGTH_SHORT).show()
                else OfflineWake.setup(a)
            }
        }
        top.addView(status,LinearLayout.LayoutParams(0,-2,1f))
        top.addView(toggle,dp(64),dp(48))
        card.addView(top)
        val stats = TextView(a).apply {
            textSize=14f; setTextColor(Color.WHITE);gravity=Gravity.CENTER_VERTICAL
            minHeight=dp(54)
            setOnClickListener {
                AlertDialog.Builder(a).setTitle("Security log • today")
                    .setMessage(SafetyLog.lines(a).joinToString("\n").ifBlank { "No events yet." })
                    .setPositiveButton("Close",null).setNeutralButton("Scam Shield") {_,_->
                        a.startActivity(Intent(a,ShieldActivity::class.java))
                    }.show()
            }
        }
        card.addView(stats)
        val actions = line()
        fun action(title:String, click:()->Unit) {
            actions.addView(Button(a).apply {
                text=title;isAllCaps=false;textSize=13f;minHeight=dp(48)
                setTextColor(Color.WHITE);backgroundTintList=android.content.res.ColorStateList.valueOf(0xff254b86.toInt())
                setOnClickListener {click()}
            },LinearLayout.LayoutParams(0,-2,1f))
        }
        action("Emergency contacts") { a.startActivity(Intent(a,RescueSetup::class.java)) }
        action("Find my phone") {
            if (Finder.playing) Finder.stop()
            else AlertDialog.Builder(a).setTitle("Test alarm sound?")
                .setMessage("Plays for 8 seconds on the alarm channel. Keep the phone away from your ears.")
                .setPositiveButton("Play") {_,_-> Toast.makeText(a,Finder.play(a,8000),Toast.LENGTH_SHORT).show() }
                .setNegativeButton("Cancel",null).show()
        }
        card.addView(actions)
        val refresh = object: Runnable {
            override fun run() {
                if (!card.isAttachedToWindow) return
                if (card.isShown) {
                    val on=OfflineWake.active
                    toggle.isChecked=on
                    status.text=if(on) "Voice service  •  Active" else "Voice service  •  Inactive"
                    val blocked=SafetyLog.count(a,"Blocked spam call")
                    val fake=SafetyLog.count(a,"Suspected fake SMS")
                    stats.text="TODAY    •    Security log   ›\n$blocked blocked calls    ·    $fake suspected fake SMS"
                    (actions.getChildAt(1) as Button).text=if(Finder.playing) "Stop sound" else "Find my phone"
                }
                card.postDelayed(this,1500)
            }
        }
        card.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v:View) {v.post(refresh)}
            override fun onViewDetachedFromWindow(v:View) {v.removeCallbacks(refresh)}
        })
        parent.addView(card,LinearLayout.LayoutParams(-1,-2).apply {setMargins(0,dp(8),0,dp(10))})
    }
}
