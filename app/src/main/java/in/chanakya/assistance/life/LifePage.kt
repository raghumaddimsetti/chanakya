package `in`.chanakya.assistance.life

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.*

abstract class LifePage : Activity() {
    protected lateinit var panel:LinearLayout
    protected lateinit var result:TextView
    protected val data by lazy { getSharedPreferences("life",Context.MODE_PRIVATE) }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val d=resources.displayMetrics.density
        panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding((14*d).toInt(),8,(14*d).toInt(),16) }
        val scroll=ScrollView(this).apply {
            addView(panel); setOnApplyWindowInsetsListener { v,i -> v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom); i }
        }
        setContentView(scroll)
    }
    protected fun heading(s:String)=TextView(this).apply { text=s; textSize=23f; panel.addView(this) }
    protected fun note(s:String)=TextView(this).apply { text=s; textSize=18f; panel.addView(this) }
    protected fun output() { result=note("").apply { accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE; setTextIsSelectable(true) } }
    protected fun field(label:String,value:String=""):EditText {
        val edit=EditText(this).apply { id=View.generateViewId(); hint=label; setText(value); filters=arrayOf(android.text.InputFilter.LengthFilter(4000)) }
        note(label).labelFor=edit.id; panel.addView(edit); return edit
    }
    protected fun button(label:String,action:()->Unit)=Button(this).apply {
        text=label; isAllCaps=false; minHeight=(52*resources.displayMetrics.density).toInt(); setOnClickListener { action() }; panel.addView(this)
    }
}
