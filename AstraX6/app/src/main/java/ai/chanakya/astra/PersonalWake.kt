package ai.chanakya.astra

import kotlin.math.*
import java.io.*

typealias Phrase = List<DoubleArray>

// 20 ms mono frames. Retain normalized log-band shapes, never PCM.
object PersonalWake {
    private val coeff=DoubleArray(26){2*cos(2*PI*220.0*1.14.pow(it)/16000)}
    private val window=DoubleArray(320){.54-.46*cos(2*PI*it/319)}
    fun feature(samples:ShortArray):DoubleArray {
        val signal=DoubleArray(320){(samples[it]-.95*(if(it==0)0 else samples[it-1].toInt()))*window[it]}
        val spectrum=DoubleArray(coeff.size){i->
            var a=0.0
            var b=0.0
            for(v in signal){
                val next=v+coeff[i]*a-b
                b=a
                a=next
            }
            ln(1+max(0.0,a*a+b*b-coeff[i]*a*b))
        }
        val bands=DoubleArray(12){j->val i=j*2;(spectrum[i]+2*spectrum[i+1]+2*spectrum[i+2]+spectrum[i+3])/6}
        val mean=bands.average()
        val norm=sqrt(bands.sumOf{(it-mean)*(it-mean)}).coerceAtLeast(0.001)
        return DoubleArray(12){(bands[it]-mean)/norm}
    }
    class Segmenter {
        private var noise=70.0
        private var silence=0
        private val frames=mutableListOf<DoubleArray>()
        fun feed(samples:ShortArray):Phrase?{
            val energy=sqrt(samples.sumOf{it.toDouble()*it}/samples.size)
            val loud=energy>max(105.0,noise*2.8)
            if(frames.isEmpty() && !loud){noise=.94*noise+.06*energy;return null}
            frames.add(feature(samples))
            silence=if(loud)0 else silence+1
            if(silence<12 && frames.size<110)return null
            val length=frames.size-silence
            val result=if(length in 14..90)frames.take(length) else null
            if(length>90)noise=max(noise,energy*.6)
            frames.clear()
            silence=0
            return result
        }
    }
    fun distance(a:Phrase,b:Phrase):Double{
        if(a.isEmpty()||b.isEmpty()||max(a.size,b.size)>1.65*min(a.size,b.size))return 2.0
        var prev=DoubleArray(b.size+1){1000.0}
        prev[0]=0.0
        for(i in a.indices){
            val row=DoubleArray(b.size+1){1000.0}
            for(j in b.indices){
                if(abs(i.toDouble()/a.size-j.toDouble()/b.size)>.24)continue
                var similarity=0.0
                for(k in 0..11)similarity+=a[i][k]*b[j][k]
                val cost=1-similarity.coerceIn(-1.0,1.0)
                row[j+1]=minOf(prev[j]+2*cost,prev[j+1]+cost+.04,row[j]+cost+.04)
            }
            prev=row
        }
        return prev.last()/(a.size+b.size)
    }
    fun threshold(refs:List<Phrase>):Double{
        val median=listOf(distance(refs[0],refs[1]),distance(refs[1],refs[2]),distance(refs[0],refs[2])).sorted()[1]
        return (median*1.25+.025).coerceIn(.145,.33)
    }
    fun matches(p:Phrase,refs:List<Phrase>,limit:Double)=refs.count{distance(p,it)<=limit}>=2
    fun encode(refs:List<Phrase>):ByteArray{
        val out=ByteArrayOutputStream()
        DataOutputStream(out).use{d->refs.forEach{p->d.writeInt(p.size);p.forEach{v->v.forEach{d.writeFloat(it.toFloat())}}}}
        return out.toByteArray()
    }
    fun decode(bytes:ByteArray):List<Phrase> = DataInputStream(bytes.inputStream()).use{d->
        List(3){val n=d.readInt();require(n in 14..90);List(n){DoubleArray(12){d.readFloat().toDouble()}}}
    }
}
