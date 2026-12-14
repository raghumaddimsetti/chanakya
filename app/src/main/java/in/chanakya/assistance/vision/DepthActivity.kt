package `in`.chanakya.assistance.vision

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.*
import android.media.*
import android.os.*
import android.view.*
import android.widget.*
import java.nio.ByteOrder
import kotlin.math.*

/** Rear-facing DEPTH16 only. All camera callbacks run on the main looper. */
class DepthActivity : Activity() {
    private val handler=Handler(Looper.getMainLooper())
    private lateinit var status:TextView
    private var device:CameraDevice?=null
    private var reader:ImageReader?=null
    private var session:CameraCaptureSession?=null
    private var track:AudioTrack?=null
    private var explanation:MediaPlayer?=null
    private var generation=0
    private var rotation=0
    private var lastCue=0L
    private val stale=Runnable { status.text="Depth signal unavailable. Silence does not mean clear." }
    override fun onCreate(saved:Bundle?) {
        super.onCreate(saved)
        val layout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(24,32,24,24) }
        layout.addView(TextView(this).apply { textSize=23f; text="Stereo obstacle cues • దూర సూచనలు" })
        layout.addView(TextView(this).apply { textSize=18f; text="Hold the phone upright, back camera forward. Beeps indicate measured surfaces within two metres. Nearer surfaces beep faster. Centre plays on both channels. Silence is inconclusive. Continue using your cane or guide." })
        status=TextView(this).apply { textSize=21f }; layout.addView(status)
        layout.addView(Button(this).apply { text="Retry depth sensor"; setOnClickListener { closeDepth(); openDepth() } })
        layout.addView(Button(this).apply { text="Back to Vision Eye"; setOnClickListener { finish() } })
        setContentView(ScrollView(this).apply { addView(layout) })
    }
    override fun onResume() { super.onResume(); openDepth() }
    private fun unavailable() {
        closeDepth()
        status.text="Measured distance unavailable on this camera. No walking guidance."
        explanation=MediaPlayer.create(this,`in`.chanakya.assistance.R.raw.depth_missing)?.apply { start() }
    }
    private fun openDepth() {
        if (checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) { unavailable(); return }
        val token=++generation
        val manager=getSystemService(CameraManager::class.java)
        try {
            val id=manager.cameraIdList.firstOrNull {
                val c=manager.getCameraCharacteristics(it)
                c.get(CameraCharacteristics.LENS_FACING)==CameraCharacteristics.LENS_FACING_BACK &&
                    c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT)==true &&
                    !c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)?.getOutputSizes(ImageFormat.DEPTH16).isNullOrEmpty()
            } ?: run { unavailable(); return }
            val c=manager.getCameraCharacteristics(id)
            val displayDegrees=windowManager.defaultDisplay.rotation*90
            rotation=((c.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0)-displayDegrees+360)%360
            val size=c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!.getOutputSizes(ImageFormat.DEPTH16).minBy { abs(it.width-320) }
            val stream=ImageReader.newInstance(size.width,size.height,ImageFormat.DEPTH16,2)
            reader=stream
            stream.setOnImageAvailableListener({ source ->
                if (generation==token) source.acquireLatestImage()?.use { update(it) }
            },handler)
            status.text="Starting measured depth…"
            manager.openCamera(id,object:CameraDevice.StateCallback() {
                override fun onOpened(opened:CameraDevice) {
                    if (generation!=token) { opened.close(); return }
                    device=opened
                    try {
                        opened.createCaptureSession(listOf(stream.surface),object:CameraCaptureSession.StateCallback(){
                            override fun onConfigured(s:CameraCaptureSession) {
                                if(generation!=token) { s.close(); return }
                                session=s
                                try {
                                    val request=opened.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply { addTarget(stream.surface) }.build()
                                    s.setRepeatingRequest(request,null,handler); handler.postDelayed(stale,2000)
                                } catch (_:Exception) { unavailable() }
                            }
                            override fun onConfigureFailed(s:CameraCaptureSession) { s.close(); if(generation==token) unavailable() }
                        },handler)
                    } catch (_:Exception) { unavailable() }
                }
                override fun onDisconnected(d:CameraDevice) { d.close(); if(generation==token) unavailable() }
                override fun onError(d:CameraDevice,error:Int) { d.close(); if(generation==token) unavailable() }
            },handler)
        } catch (_:Exception) { unavailable() }
    }
    private fun update(image:Image) {
        val plane=image.planes[0]
        val buffer=plane.buffer.order(ByteOrder.nativeOrder())
        val zones=Array(3){ mutableListOf<Int>() }
        for (y in image.height/8 until image.height*7/8 step max(1,image.height/32)) {
            for (x in image.width/8 until image.width*7/8 step max(1,image.width/32)) {
                val offset=y*plane.rowStride+x*plane.pixelStride
                if(offset+1>=buffer.limit()) continue
                val word=buffer.getShort(offset).toInt() and 0xffff
                val confidence=word ushr 13
                val mm=word and 0x1fff
                if ((confidence in 1..5) || mm !in 1..2000) continue
                val horizontal=when(rotation) {
                    90 -> 1.0-y.toDouble()/image.height
                    180 -> 1.0-x.toDouble()/image.width
                    270 -> y.toDouble()/image.height
                    else -> x.toDouble()/image.width
                }
                zones[(horizontal*3).toInt().coerceIn(0,2)].add(mm)
            }
        }
        handler.removeCallbacks(stale); handler.postDelayed(stale,2000)
        val nearest=zones.mapIndexedNotNull { index,values ->
            if(values.size<6) null else index to values.sorted()[values.size/5]
        }.minByOrNull { it.second }
        if(nearest==null) { status.text="No reliable nearby reading. Silence does not mean clear."; return }
        val (zone,mm)=nearest
        val now=SystemClock.elapsedRealtime()
        if(now-lastCue<(if(mm<750) 260 else if(mm<1250) 480 else 800)) return
        lastCue=now
        status.text=listOf("Left","Centre","Right")[zone]+" • approximately "+String.format(java.util.Locale.US,"%.1f m",mm/1000.0)
        beep(zone)
    }
    private fun beep(zone:Int) {
        val rate=16000
        val frames=1200
        val samples=ShortArray(frames*2)
        for(i in 0 until frames) {
            val tone=(sin(2*Math.PI*840*i/rate)*sin(Math.PI*i/frames)*9000).toInt().toShort()
            if(zone!=2) samples[2*i]=tone
            if(zone!=0) samples[2*i+1]=tone
        }
        track?.release(); track=null
        runCatching {
            val next=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(samples.size*2).build()
            track=next
            if(next.write(samples,0,samples.size)==samples.size) next.play()
        }.onFailure { status.text="Stereo output unavailable." }
    }
    private fun closeDepth() {
        generation++; handler.removeCallbacks(stale)
        session?.close(); session=null; device?.close(); device=null
        reader?.close(); reader=null; track?.release(); track=null
        explanation?.release(); explanation=null
    }
    override fun onPause() { closeDepth(); super.onPause() }
}
