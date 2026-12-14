package `in`.chanakya.assistance.guard

import org.junit.Test
import org.junit.Assert.*

class OfflineGuardTest {
    @Test fun immediateRed() {
        listOf("OTP","KYC","arrest","POLICE","Lottery","link","O.T.P","K Y C","ఓటీపీ","ఓటిపి","ఓ టీ పీ","పోలీసులు","లింక్","https://example.org").forEach {
            assertTrue(it,ScamAnalyzer.localRed("Message: $it!"))
        }
    }
    @Test fun unrelatedWords() {
        assertFalse(ScamAnalyzer.localRed("blink twice at a hotspot"))
    }
}
