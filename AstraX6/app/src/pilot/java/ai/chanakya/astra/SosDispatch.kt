package ai.chanakya.astra

import android.Manifest.permission.*
import android.annotation.SuppressLint
import android.app.*
import android.content.*
import android.location.Location
import android.net.Uri
import android.os.*
import android.telecom.TelecomManager
import android.telephony.SmsManager
import com.google.android.gms.location.*
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale

private const val SOS_CHANNEL="sos108"
private fun Context.sosStatus(id:Int,text:String,action:PendingIntent?=null) {
    runCatching {
        val nm=getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(SOS_CHANNEL,"Emergency SOS",NotificationManager.IMPORTANCE_HIGH))
        val b=Notification.Builder(this,SOS_CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Chanakaya SOS").setContentText(text).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setStyle(Notification.BigTextStyle().bigText(text)).setAutoCancel(action==null)
        if(action!=null) b.setOngoing(true).addAction(Notification.Action.Builder(null,"Cancel SOS",action).build())
        nm.notify(id,b.build())
    }
}

class SosResult : BroadcastReceiver() {
    override fun onReceive(c:Context,i:Intent) {
        val n=i.getIntExtra("index",-1)
        if(n !in 0..2) return
        val event=if(resultCode==Activity.RESULT_OK) "SOS SMS sent" else "SOS SMS failed"
        SafetyLog.write(c,event)
        c.sosStatus(1090+n,"$event • contact "+(n+1))
    }
}

class SosDispatch(private val service:ChanakayaVoiceService) {
    private val main=Handler(Looper.getMainLooper())
    private var token:CancellationTokenSource?=null
    private var fix:Location?=null
    private var generation=0
    var pending=false
        private set
    private var last=-120000L

    @SuppressLint("MissingPermission")
    fun begin(canLocate:Boolean,complete:()->Unit):Boolean {
        if(pending || SystemClock.elapsedRealtime()-last<60000L || !Rescue.armed(service)) return false
        val numbers=Rescue.contacts(service)
        if(numbers.isEmpty()) return false
        val nm=service.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(SOS_CHANNEL,"Emergency SOS",NotificationManager.IMPORTANCE_HIGH))
        if(!nm.areNotificationsEnabled() || nm.getNotificationChannel(SOS_CHANNEL)?.importance==NotificationManager.IMPORTANCE_NONE)
            return false
        val id=++generation
        if (OfflineWake.monitoring) return false
        pending=true
        fix=null
        val cancel=PendingIntent.getService(service,1080,Intent(service,ChanakayaVoiceService::class.java)
            .setAction("CANCEL_SOS").putExtra("generation",id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        service.sosStatus(1080,"In 10 seconds • alert ${numbers.size} contacts and call the primary. Cancel now if unintended.",cancel)
        SafetyLog.write(service,"SOS countdown")
        main.postDelayed({
            if(!pending || id!=generation) return@postDelayed
            val point=fix
            clear()
            if(Rescue.armed(service) && Rescue.contacts(service)==numbers) {
                last=SystemClock.elapsedRealtime()
                dispatch(numbers,point)
            }
            complete()
        },10000)
        if(canLocate) runCatching {
            val source=CancellationTokenSource()
            token=source
            val req=CurrentLocationRequest.Builder().setMaxUpdateAgeMillis(0).setDurationMillis(9200)
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY).build()
            LocationServices.getFusedLocationProviderClient(service).getCurrentLocation(req,source.token)
                .addOnSuccessListener { loc -> if(pending && id==generation) fix=loc }
        }
        return true
    }
    private fun clear() {
        pending=false
        main.removeCallbacksAndMessages(null)
        token?.cancel()
        token=null
        fix=null
        service.getSystemService(NotificationManager::class.java).cancel(1080)
    }
    fun cancel(id:Int=generation):Boolean {
        if(!pending || id!=generation) return false
        clear()
        SafetyLog.write(service,"SOS cancelled")
        service.sosStatus(1081,"SOS cancelled. No SMS or call requested.")
        return true
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun dispatch(numbers:List<String>,point:Location?) {
        val current=point?.takeIf { (SystemClock.elapsedRealtimeNanos()-it.elapsedRealtimeNanos) in 0L..15000000000L }
        val location=if(current==null) "Location unavailable." else
            String.format(Locale.US,"https://maps.google.com/?q=%.6f,%.6f (~%.0f m)",current.latitude,current.longitude,current.accuracy)
        val text="SOS! I need help. Please call me immediately. $location"
        numbers.forEachIndexed { index,number ->
            runCatching {
                check(Rescue.allowed(service,SEND_SMS))
                val manager=if(Build.VERSION.SDK_INT>=31) service.getSystemService(SmsManager::class.java) else SmsManager.getDefault()
                val callback=PendingIntent.getBroadcast(service,1090+index,Intent(service,SosResult::class.java)
                    .putExtra("index",index),PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE)
                manager.sendTextMessage(number,null,text,callback,null)
                SafetyLog.write(service,"SOS SMS requested")
            }.onFailure {
                SafetyLog.write(service,"SOS SMS failed")
                service.sosStatus(1090+index,"SMS request failed for contact "+(index+1))
            }
        }
        val dial=Uri.fromParts("tel",numbers.first(),null)
        val launched=runCatching {
            check(Rescue.allowed(service,CALL_PHONE))
            service.getSystemService(TelecomManager::class.java).placeCall(dial,Bundle().apply {
                putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE,true)
            })
        }.isSuccess
        val result=if(launched) "SOS call requested" else "SOS call failed"
        SafetyLog.write(service,result)
        service.sosStatus(1081,result+(if(current==null) " • location unavailable" else " • location included in SMS request"))
    }
}
