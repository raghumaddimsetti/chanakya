package `in`.chanakya.assistance.wake

import org.junit.Assert.*
import org.junit.Test

class ConversationTest {
    @Test fun languageFallbackIsBounded() {
        for(error in listOf(12,13)) {
            assertEquals("en-IN",retryLanguage("te-IN",error))
            assertNull(retryLanguage("en-IN",error))
        }
        assertNull(retryLanguage("te-IN",9))
    }
    @Test fun memoryDropsOldestPair() {
        val memory=Conversation<Int>()
        for(i in 1..9 step 2) memory.remember(i,i+1)
        assertEquals((5..10).toList(),memory.snapshot())
    }
    @Test fun situations() {
        assertEquals(Route.CALM,route("Naku chala kopam vastundi"))
        assertEquals(Route.CALM,route("Tanu nannu mosam chesindi"))
        assertEquals(Route.SCAM,route("Police ani call chesaru"))
        assertEquals(Route.SCAM,route("ఓ టి పి చెప్పమన్నారు"))
        assertEquals(Route.TALK,route("exam revision plan"))
        assertEquals(Route.TALK,route("camera price entha"))
        assertEquals(Route.VISION,route("నా ముందు ఏముందో చెప్పు"))
        assertEquals(Route.CROP,route("Panta aaku chudu"))
        assertEquals(Route.CALM,responseRoute(Route.TALK,"SAD"))
        assertEquals(Route.SCAM,responseRoute(Route.SCAM,"NORMAL"))
        assertEquals(Route.TALK,responseRoute(Route.CALM,"HAPPY"))
    }
}
