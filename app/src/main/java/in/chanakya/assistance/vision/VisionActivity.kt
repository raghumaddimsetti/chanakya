package `in`.chanakya.assistance.vision

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaPlayer
import android.net.*
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import `in`.chanakya.assistance.BuildConfig
import `in`.chanakya.assistance.R
import `in`.chanakya.assistance.voice.TeluguVoice
import java.util.concurrent.Executors

class VisionActivity : ComponentActivity() {
    private lateinit var preview:PreviewView
    private lateinit var status:TextView
    private lateinit var modes:Spinner
    private lateinit var capture:Button
    private val worker = Executors.newSingleThreadExecutor()
    private var camera:ImageCapture? = null
    private var pending:VisionMode? = null
    private var busy = false
    @Volatile private var generation = 0
    private var tts:TextToSpeech? = null
    private var speechReady = false
    private var audio:MediaPlayer? = null
    private lateinit var controls:LinearLayout
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) bindCamera() else { pending=null; message("Camera permission is needed for pictures. SOS remains available.") }
    }
    private val voice = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) {
            val mode = it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstNotNullOfOrNull(VisionMode::command)
            if (mode != null) { pending=mode; modes.setSelection(mode.ordinal); preview.post { consumeCommand() } }
            else message("Command unclear. Say “Na mundu emundo cheppu” or “Panta aaku chudu”.")
        }
    }
    private fun dp(n:Int)=(resources.displayMetrics.density*n).toInt()
    private fun action(label:String, run:()->Unit)=Button(this).apply {
        text=label; isAllCaps=false; minHeight=dp(52); setOnClickListener { run() }; controls.addView(this)
    }
    private fun message(value:String) { status.text=value }
    override fun onCreate(saved:Bundle?) {
        super.onCreate(saved)
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        val layout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK)
            setOnApplyWindowInsetsListener { v,i -> v.setPadding(i.systemWindowInsetLeft,0,i.systemWindowInsetRight,i.systemWindowInsetBottom); i }
        }
        preview=PreviewView(this).apply { contentDescription="Camera preview. Tap to describe"; setOnClickListener { takePicture() } }
        layout.addView(preview,LinearLayout.LayoutParams(-1,0,1f))
        controls=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(12),0,dp(12),0) }
        val scroll=ScrollView(this).apply { addView(controls) }
        layout.addView(scroll,LinearLayout.LayoutParams(-1,0,1.4f)); setContentView(layout)
        status=TextView(this).apply { textSize=19f; setTextColor(Color.WHITE); accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE; controls.addView(this) }
        message("Vision Eye • Capture sends one picture to Gemini. Tap Voice command to speak.")
        modes=Spinner(this).apply {
            contentDescription="What to read"; adapter=ArrayAdapter(this@VisionActivity,android.R.layout.simple_spinner_dropdown_item,VisionMode.values().map { it.label })
            controls.addView(this)
        }
        capture=action("చిత్రం చదవండి • Capture and read") { takePicture() }
        action("వాయిస్ కమాండ్ • Voice command") {
            stopSpeech()
            try { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"te-IN").putExtra(RecognizerIntent.EXTRA_PROMPT,"నా ముందు ఏముందో చెప్పు / పంట ఆకు చూడు")) }
            catch (_:ActivityNotFoundException) { message("Speech recognition unavailable. Use Capture and read.") }
        }
        action("Obstacle cues • Stereo depth") { startActivity(Intent(this,DepthActivity::class.java)) }
        action("Cyber Crime • 1930") { dial("1930") }
        action("Tele-MANAS • 14416") { dial("14416") }
        action("నమ్మకమైన వ్యక్తి • Trusted contact") {
            val number=getSharedPreferences("guardian",MODE_PRIVATE).getString("contact",null)
            if (number.isNullOrBlank()) message("Set your trusted contact in Build & Life.") else dial(number)
        }
        action("Home") { finish() }
        tts=TextToSpeech(this) { result -> if (!isDestroyed) speechReady=result==TextToSpeech.SUCCESS && tts?.let(TeluguVoice::configureSpeech)==true }
        if (saved == null) pending=VisionMode.values().find { it.name==intent.getStringExtra("capture") }
        modes.setSelection(pending?.ordinal ?: saved?.getInt("mode") ?: 0)
        preview.previewStreamState.observe(this) { consumeCommand() }
        if (checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) bindCamera() else permission.launch(Manifest.permission.CAMERA)
    }
    private fun dial(number:String) {
        try { startActivity(Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",number,null))) }
        catch (_:ActivityNotFoundException) { message("Dial $number on a phone with calling service.") }
    }
    private fun bindCamera() {
        val result=ProcessCameraProvider.getInstance(this)
        result.addListener({
            if (!isDestroyed && !isFinishing) runCatching {
                val provider=result.get()
                val display=Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
                val still=ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                provider.bindToLifecycle(this,CameraSelector.DEFAULT_BACK_CAMERA,display,still)
                camera=still
            }.onFailure { pending=null; message("Back camera unavailable. SOS dialers are ready.") }
        },ContextCompat.getMainExecutor(this))
    }
    private fun consumeCommand() {
        val mode=pending ?: return
        if (!hasWindowFocus() || camera==null || preview.previewStreamState.value!=PreviewView.StreamState.STREAMING) return
        pending=null; modes.setSelection(mode.ordinal); takePicture()
    }
    override fun onWindowFocusChanged(focus:Boolean) { super.onWindowFocusChanged(focus); if (focus && ::preview.isInitialized) consumeCommand() }
    private fun takePicture() {
        if (busy) return
        if (checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) { permission.launch(Manifest.permission.CAMERA); return }
        val still=camera
        if (still==null || preview.previewStreamState.value!=PreviewView.StreamState.STREAMING) { message("Camera is not ready. Try again."); return }
        stopSpeech()
        if (BuildConfig.API_URL.isBlank() || getSystemService(ConnectivityManager::class.java).activeNetwork==null) { offline(); return }
        val mode=VisionMode.values()[modes.selectedItemPosition]
        val token=++generation
        busy=true; capture.isEnabled=false; message("చిత్రం చదువుతున్నాను…")
        still.targetRotation=preview.display.rotation
        still.takePicture(worker,object:ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image:ImageProxy) {
                val response=runCatching {
                    val encoded=try { if (generation!=token) return; VisionRequest.encode(image) } finally { image.close() }
                    if (generation!=token) return
                    VisionRequest.describe(mode,encoded)
                }.getOrNull()
                runOnUiThread {
                    if (generation==token) {
                        busy=false; capture.isEnabled=true
                        if (response==null) offline() else { message(response); narrate(response) }
                    }
                }
            }
            override fun onError(exception:ImageCaptureException) { runOnUiThread { if (generation==token) { busy=false; capture.isEnabled=true; offline() } } }
        })
    }
    private fun narrate(text:String) {
        if (!speechReady) { status.announceForAccessibility(text); return }
        text.chunked(1800).forEachIndexed { i,part -> tts?.speak(part,if(i==0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,null,"vision-$i") }
    }
    private fun offline() {
        message(getString(R.string.vision_offline))
        audio?.release(); audio=MediaPlayer.create(this,R.raw.vision_offline)?.apply { start() }
    }
    private fun stopSpeech() { tts?.stop(); audio?.release(); audio=null }
    override fun onPause() { generation++; busy=false; capture.isEnabled=true; stopSpeech(); super.onPause() }
    override fun onSaveInstanceState(out:Bundle) { out.putInt("mode",modes.selectedItemPosition); super.onSaveInstanceState(out) }
    override fun onDestroy() { worker.shutdown(); tts?.shutdown(); super.onDestroy() }
}
