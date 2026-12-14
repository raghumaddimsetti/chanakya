package `in`.chanakya.assistance.life

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.*
import android.media.*
import android.os.*
import android.widget.*
import java.io.File
import java.time.Instant
import java.util.UUID
import org.json.JSONObject

class RecorderActivity:LifePage() {
    private val family by lazy { intent.getBooleanExtra("family",false) }
    private var recorder:MediaRecorder?=null
    private var player:MediaPlayer?=null
    private var temp:File?=null
    private var started=0L
    private var fix:Location?=null
    private var listener:LocationListener?=null
    private val location by lazy { getSystemService(Context.LOCATION_SERVICE) as LocationManager }
    private lateinit var consent:CheckBox
    private lateinit var start:Button
    private lateinit var stop:Button
    private lateinit var facts:EditText
    private lateinit var destination:Spinner
    private lateinit var history:Spinner
    private val directory by lazy { File(filesDir,"evidence").also { it.mkdirs() } }
    override fun onCreate(s:Bundle?) {
        super.onCreate(s); heading(if(family) "Family calming voice" else "Evidence recorder")
        note(if(family) "The family member records their own reassuring message. The original clip plays during a high-stress alert." else "Foreground recording only. Audio stays on this phone. GPS, when available, is saved with its fix time and accuracy. Leaving this screen stops recording.")
        consent=CheckBox(this).apply { text=if(family) "I am the speaker and consent to recording and replay." else "Everyone being recorded has agreed."; panel.addView(this) }
        start=button("● Start recording") {
            if(!consent.isChecked) result.text="Confirm consent first."
            else {
                val permissions=mutableListOf<String>()
                if(!granted(Manifest.permission.RECORD_AUDIO)) permissions+=Manifest.permission.RECORD_AUDIO
                if(!family && !granted(Manifest.permission.ACCESS_FINE_LOCATION) && !granted(Manifest.permission.ACCESS_COARSE_LOCATION)) permissions.addAll(listOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))
                if(permissions.isEmpty()) begin() else requestPermissions(permissions.toTypedArray(),6)
            }
        }
        stop=button("■ Stop and save") { finishRecording() }; stop.isEnabled=false
        if(!family) {
            history=Spinner(this).apply { contentDescription="Saved evidence recording"; panel.addView(this) }; refresh()
            facts=field("Incident in your own words • amount, UTR, date, suspect number if known")
            destination=Spinner(this).apply { adapter=ArrayAdapter(this@RecorderActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Cyber Crime / 1930","Local police station")); panel.addView(this) }
            button("Generate Telugu + English complaint draft") { complaint() }
        }
        button("Play saved recording") {
            val file=if(family) File(filesDir,"family.m4a") else history.selectedItem?.toString()?.let { File(directory,it) }
            if(recorder!=null || file?.isFile!=true) result.text="Stop and save a recording first." else {
                player?.release(); player=runCatching { MediaPlayer().apply { setDataSource(file.path); prepare(); start() } }.getOrNull()
                if(player==null) result.text="Audio unavailable."
            }
        }
        output()
    }
    private fun granted(p:String)=checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==6 && consent.isChecked && granted(Manifest.permission.RECORD_AUDIO)) begin()
        else result.text="Microphone permission required."
    }
    private fun begin() {
        if(recorder!=null) return
        player?.release(); player=null; started=System.currentTimeMillis(); fix=null
        val file=File(cacheDir,"capture-"+UUID.randomUUID()+".m4a")
        val r=MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC); r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC); r.setOutputFile(file.path)
            r.setMaxDuration(if(family) 60000 else 900000)
            r.setOnInfoListener { _,what,_ -> if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) finishRecording() }
            r.prepare(); r.start(); recorder=r; temp=file
        } catch (_:Exception) { r.release(); file.delete(); result.text="Could not start the microphone."; return }
        start.isEnabled=false; stop.isEnabled=true; result.text="● RECORDING • tap Stop and save"
        if(!family && granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            val l=object:LocationListener {
                override fun onLocationChanged(value:Location) { if(value.time>=started-5000) fix=value }
                override fun onProviderEnabled(provider:String) {}
                override fun onProviderDisabled(provider:String) {}
                override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?) {}
            }
            listener=l; runCatching { location.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000L,1f,l) }
        }
    }
    private fun finishRecording() {
        val r=recorder ?: return
        recorder=null; listener?.let { runCatching { location.removeUpdates(it) } }; listener=null
        val success=runCatching { r.stop() }.isSuccess; r.release()
        val file=temp; temp=null
        stop.isEnabled=false; start.isEnabled=true
        if(!success || file==null || file.length()==0L) { file?.delete(); result.text="Clip too short or interrupted. Try again."; return }
        val target=if(family) File(filesDir,"family.m4a") else File(directory,"${started}-${UUID.randomUUID()}.m4a")
        try {
            android.system.Os.rename(file.path,target.path)
            if(!family) {
                val info=JSONObject().put("start",Instant.ofEpochMilli(started)).put("end",Instant.now())
                fix?.let { info.put("gps","${it.latitude}, ${it.longitude} ±${it.accuracy} m at ${Instant.ofEpochMilli(it.time)}") }
                File(directory,target.name+".json").writeText(info.toString()); refresh()
            }
            result.text=if(family) "Consented calming clip saved." else "Saved on this phone • "+if(fix==null) "GPS unavailable." else "GPS fix included."
        } catch (_:Exception) { file.delete(); result.text="Unable to save complete recording details." }
    }
    private fun refresh() {
        history.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,directory.list()?.filter { it.endsWith(".m4a") }?.sortedDescending().orEmpty())
    }
    private fun complaint() {
        val name=history.selectedItem?.toString() ?: ""
        val info=runCatching { JSONObject(File(directory,name+".json").readText()) }.getOrNull()
        val to=destination.selectedItem.toString()
        val details=facts.text.toString().ifBlank { "[Describe incident / ఘటన వివరాలు]" }
        val attachment=if(name.isEmpty()) "None selected" else name
        val evidence="Recording UTC: "+(info?.optString("start") ?: "Unavailable")+" — "+(info?.optString("end") ?: "Unavailable")+"\nGPS: "+(info?.optString("gps","Unavailable") ?: "Unavailable")+"\nAudio: "+attachment
        result.text="DRAFT / ముసాయిదా — $to\n\nకు: సంబంధిత అధికారి\nవిషయం: ఘటనపై ఫిర్యాదు\nనా వివరాలు: [పేరు, సంప్రదింపు]\nనా వాంగ్మూలం: $details\nపై వివరాలను పరిశీలించి చర్య తీసుకోవాలని కోరుతున్నాను.\nతేదీ / సంతకం: ______\n\nTo the officer in charge, $to\nSubject: Request to examine reported incident\nComplainant: [name and contact]\nMy statement: $details\nPlease examine the information and take appropriate action.\nDate / signature: ______\n\nఆధారాల వివరాలు / Evidence details\n$evidence\n\nReview before submission. No report has been filed."
    }
    override fun onPause() { finishRecording(); player?.release(); player=null; super.onPause() }
}
