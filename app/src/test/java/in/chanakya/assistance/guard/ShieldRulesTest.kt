package `in`.chanakya.assistance.guard

import org.junit.Assert.*
import org.junit.Test

class ShieldRulesTest {
    @Test fun calls() {
        assertTrue(ShieldRules.spam("+91 1401234567",false) { false })
        assertFalse(ShieldRules.spam("1401234567",true) { true })
        assertTrue(ShieldRules.spam("+91-9876543210",false) { it=="9876543210" })
        assertFalse(ShieldRules.spam("9876543210",false) { false })
        assertFalse(ShieldRules.spam("unknown",false) { true })
    }
    @Test fun messages() {
        listOf("bank","KYC","electricity","lottery","https://BIT.LY/abc","tinyurl.com/a","బ్యాంక్").forEach {
            assertTrue(it,ShieldRules.fake("+91 9876543210",it))
        }
        assertFalse(ShieldRules.fake("AD-BANK","bank KYC"))
        assertFalse(ShieldRules.fake("9876543210","bit.ly.example.org"))
        assertFalse(ShieldRules.fake("9876543210","Happy birthday"))
    }
    @Test fun keywords() {
        listOf("OTP","o t p","CVV","c v v","Pin","Police","digital arrest","Bank Block","ఓటీపీ").forEach {
            assertTrue(it,ShieldRules.danger(it))
        }
        assertFalse(ShieldRules.danger("spinning"))
    }
}
