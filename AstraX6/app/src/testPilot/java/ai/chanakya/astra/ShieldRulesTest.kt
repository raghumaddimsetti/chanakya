package ai.chanakya.astra

import org.junit.Assert.*
import org.junit.Test

class ShieldRulesTest {
    @Test fun spokenInitials() {
        listOf("otp","o teepee","oh teepee","oh t pee","give me your o teepee","see vee vee","c vee vee","p i n","pin").forEach { assertTrue(it,ShieldRules.scamSpeech(it)) }
        listOf("teepee","o t","see","play music","what time is it","opt","civic","spinning").forEach { assertFalse(it,ShieldRules.scamSpeech(it)) }
    }
    @Test fun calls() {
        assertTrue(ShieldRules.spam("+91 140-123-4567",false,false))
        assertFalse(ShieldRules.spam("1401234567",true,true))
        assertFalse(ShieldRules.spam("9876543210",true,true))
        assertTrue(ShieldRules.spam("9876543210",false,true))
        assertFalse(ShieldRules.spam("9876543210",false,false))
        assertFalse(ShieldRules.spam("+1 1401234567",false,true))
        assertFalse(ShieldRules.spam("private",false,true))
        assertEquals("9876543210",ShieldRules.national("0091 98765 43210"))
    }
    @Test fun sms() {
        for (word in listOf("bank","eKYC","electricity","lottery","బ్యాంక్","K.Y.C"))
            assertEquals(ShieldRules.Risk.SUSPECTED_FAKE,ShieldRules.sms("+91 9876543210",word))
        for (url in listOf("https://BIT.LY/test","tinyurl.com/a","t.co/x","bit\u200B.ly/test","bank xyz.in"))
            assertEquals(ShieldRules.Risk.SUSPECTED_FAKE_LINK,ShieldRules.sms("9876543210",url))
        for (sender in listOf("AX-BANK","1234","1234567890","+44 9876543210"))
            assertEquals(ShieldRules.Risk.NONE,ShieldRules.sms(sender,"KYC bit.ly/x"))
        for (body in listOf("hi","bit.ly.example.com","unbanked","spinning","notbit.ly/x"))
            assertEquals(ShieldRules.Risk.NONE,ShieldRules.sms("9876543210",body))
    }
    @Test fun speech() {
        for (s in listOf("OTP","C.V.V","PIN","police","digital arrest","bank block","oh tee pea","c v v","bank blocked"))
            assertTrue(s,ShieldRules.scamSpeech(s))
        for (s in listOf("spinning","hotpot","new bank","hello","[unk]"))
            assertFalse(s,ShieldRules.scamSpeech(s))
    }
}
