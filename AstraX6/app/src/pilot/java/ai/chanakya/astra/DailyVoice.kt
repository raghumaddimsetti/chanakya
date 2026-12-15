package ai.chanakya.astra

import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.hardware.camera2.*
import android.media.*
import android.os.*
import android.provider.AlarmClock

object Finder {
    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    val playing get() = player != null
    fun stop() {
        main.removeCallbacksAndMessages(null)
        player?.release()
        player = null
    }
    fun play(context: Context, duration: Long = 30000): String {
        stop()
        val c = context.applicationContext
        if (c.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_ALARM) == 0)
            return "Alarm volume is zero. Raise it in sound settings."
        return runCatching {
            val tone = RingtoneManager.getActualDefaultRingtoneUri(c,RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val sound = MediaPlayer()
            player = sound
            sound.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            sound.setDataSource(c,tone)
            sound.isLooping = true
            sound.setVolume(1f,1f)
            sound.prepare()
            sound.start()
            main.postDelayed({stop()},duration)
            "Playing find my phone alarm"
        }.getOrElse { stop(); "Alarm sound unavailable" }
    }
}

object DailyVoice {
    val utility = listOf("torch on","torch off","battery status","where is my phone","find my phone","stop alarm","set alarm")
    private val hours = "one two three four five six seven eight nine ten eleven twelve".split(" ")
    private val minutes = mapOf("fifteen" to 15, "thirty" to 30,"forty five" to 45)
    val alarmWords = hours.flatMap { h -> listOf(""," fifteen"," thirty"," forty five").flatMap { m ->
        listOf("am","pm").map { "set alarm for $h$m $it" }
    } }
    fun alarm(text:String): Action.Alarm? {
        val s = Commands.normalize(text)
        val prefix = Regex("""^set (?:an )?alarm(?: for| at)? """)
        if (!prefix.containsMatchIn(s) && !s.startsWith("alarm ") && !s.contains("అలారం")) return null
        val words = s.replaceFirst(prefix,"").split(" ")
        val h = hours.indexOf(words.first())+1
        if (h>0 && words.last() in setOf("am","pm")) {
            val part=words.drop(1).dropLast(1).joinToString(" ")
            val minute = if (part.isEmpty()) 0 else minutes[part] ?: return null
            return Action.Alarm(h%12 + if (words.last()=="pm") 12 else 0,minute)
        }
        return Actions.parse(s) as? Action.Alarm
    }
    fun handle(c:Context,raw:String):String? {
        val s=Commands.normalize(raw)
        when (s) {
            "torch on","flashlight on","టార్చ్ ఆన్","turn on the torch" -> return torch(c,true)
            "torch off","flashlight off","టార్చ్ ఆఫ్","turn off the torch" -> return torch(c,false)
            "battery status","battery","బ్యాటరీ ఎంత" -> {
                val level=c.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                return if(level in 0..100) "Battery $level percent" else "Battery level unavailable"
            }
            "where is my phone","find my phone","నా ఫోన్ ఎక్కడ" -> return Finder.play(c)
            "stop alarm" -> { Finder.stop(); return "Finder stopped" }
        }
        val a=alarm(s)
        if (a == null && s !in setOf("set alarm","set an alarm","అలారం")) return null
        val i=Intent(AlarmClock.ACTION_SET_ALARM).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if(a!=null) i.putExtra(AlarmClock.EXTRA_HOUR,a.hour).putExtra(AlarmClock.EXTRA_MINUTES,a.minute)
            .putExtra(AlarmClock.EXTRA_SKIP_UI,true)
        return runCatching {
            c.startActivity(i)
            if (a==null) "Choose the time in Clock" else "Alarm requested for %02d:%02d. Check Clock.".format(a.hour,a.minute)
        }.getOrElse { "Clock unavailable" }
    }
    private fun torch(c:Context,on:Boolean):String {
        if(c.checkSelfPermission(android.Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)
            return "Allow camera for torch in Emergency contacts and utilities."
        return runCatching {
            val manager=c.getSystemService(CameraManager::class.java)
            val id=manager.cameraIdList.first { manager.getCameraCharacteristics(it)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE)==true }
            manager.setTorchMode(id,on)
            if(on) "Torch on" else "Torch off"
        }.getOrElse {"Torch unavailable"}
    }
}
