package ai.chanakya.astra

import android.content.Context
import android.media.*
import android.os.*
import android.util.Base64

class WakeMic {
    companion object {
        const val storage="personal_wake_v1"
        fun load(c:Context)=Vault.get(c,storage)?.let{PersonalWake.decode(Base64.decode(it,Base64.DEFAULT))}
        fun save(c:Context,refs:List<Phrase>){
            Vault.put(c,storage,Base64.encodeToString(PersonalWake.encode(refs),Base64.NO_WRAP))
        }
    }
    @Volatile private var cancelled=false
    fun cancel(){cancelled=true}
    fun record(refs:List<Phrase>?,finish:(Phrase?)->Unit){
        val handler=Handler(Looper.getMainLooper())
        Thread {
            var rec:AudioRecord?=null
            var found:Phrase?=null
            try{
                val mono=AudioFormat.CHANNEL_IN_MONO
                val pcm=AudioFormat.ENCODING_PCM_16BIT
                rec=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,mono,pcm,maxOf(6400,AudioRecord.getMinBufferSize(16000,mono,pcm)))
                rec.startRecording()
                check(rec.recordingState==AudioRecord.RECORDSTATE_RECORDING)
                val end=if(refs==null)SystemClock.elapsedRealtime()+6000 else Long.MAX_VALUE
                val segmenter=PersonalWake.Segmenter()
                val limit=refs?.let{PersonalWake.threshold(it)}?:0.0
                val buffer=ShortArray(320)
                var offset=0
                while(!cancelled && SystemClock.elapsedRealtime()<end){
                    val n=rec.read(buffer,offset,buffer.size-offset)
                    if(n<=0)break
                    offset+=n
                    if(offset<buffer.size)continue
                    offset=0
                    val phrase=segmenter.feed(buffer)?:continue
                    if(refs==null||PersonalWake.matches(phrase,refs,limit)){found=phrase;break}
                }
            } catch (_: SecurityException) {
                found = null
            } catch (_: Exception) {
                found = null
            } finally {
                runCatching{rec?.stop()}
                rec?.release()
                handler.post{if(!cancelled)finish(found)}
            }
        }.start()
    }
}
