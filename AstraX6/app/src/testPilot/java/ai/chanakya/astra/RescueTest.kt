package ai.chanakya.astra
import org.junit.Assert.*
import org.junit.Test

class RescueTest {
    @Test fun contactValidation() {
        assertEquals("+919876543210", Rescue.normalize("98765 43210"))
        assertEquals("+12025550123", Rescue.normalize("+1 (202) 555-0123"))
        listOf("112","911","","*123#","abc","0000000000","12345678;9876543210").forEach {
            assertNull(Rescue.normalize(it))
        }
    }
    @Test fun triggerPhrases() {
        assertFalse(Rescue.clearWord("help",0.578251,0.189))
        assertTrue(Rescue.clearWord("help",1.0,0.36))
        assertFalse(Rescue.clearWord("emergency",0.50,0.60))
        assertTrue(Rescue.clearWord("emergency",1.0,0.69))
        assertFalse(Rescue.trigger("[unk] emergency"))
        listOf("Chanakaya Help!","Emergency","chana kaya help","అత్యవసరం").forEach {
            assertTrue(it, Rescue.trigger(it))
        }
        listOf("not an emergency","emergency contacts","cancel","help","chanakaya","what is an emergency").forEach {
            assertFalse(it,Rescue.trigger(it))
        }
    }
    @Test fun alarmTime() {
        assertEquals(0,DailyVoice.alarm("Set an alarm for twelve am")?.hour)
        assertEquals(18,DailyVoice.alarm("set alarm for six thirty pm")?.hour)
        assertEquals(30,DailyVoice.alarm("set alarm for six thirty pm")?.minute)
        assertEquals(5,DailyVoice.alarm("set alarm for 5:45 am")?.hour)
        assertNull(DailyVoice.alarm("set alarm for 25:77"))
        assertNull(DailyVoice.alarm("set alarm for six yesterday am"))
        assertNull(DailyVoice.alarm("call dad"))
        DailyVoice.alarmWords.forEach {assertNotNull(it,DailyVoice.alarm(it))}
    }
}
