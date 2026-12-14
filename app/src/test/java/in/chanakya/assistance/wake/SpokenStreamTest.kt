package `in`.chanakya.assistance.wake
import org.junit.Test
import org.junit.Assert.assertEquals

class SpokenStreamTest {
    @Test fun incremental() {
        val spoken=mutableListOf<String>()
        val s=SpokenStream { mood,line -> spoken.add(mood+":"+line) }
        s.feed("SA")
        s.feed("D|నేను వింటున్నాను. ఇంకా")
        assertEquals(listOf("SAD:నేను వింటున్నాను."),spoken)
        s.feed(" చెప్పు!")
        assertEquals("నేను వింటున్నాను. ఇంకా చెప్పు!",s.finish())
        assertEquals(2,spoken.size)
    }
    @Test fun decimalAndTail() {
        val spoken=mutableListOf<String>()
        val s=SpokenStream { _,line -> spoken.add(line) }
        s.feed("NORMAL|ధర 2.")
        s.feed("5 రూపాయలు")
        s.finish()
        assertEquals(listOf("ధర 2.5 రూపాయలు"),spoken)
    }
}
