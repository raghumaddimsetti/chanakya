package ai.chanakya.astra

import org.junit.Test
import org.junit.Assert.*

class VoiceControlTest {
    @Test fun wake() {
        assertTrue(VoiceControl.wake("[unk] chana kaya"))
        assertTrue(VoiceControl.wake("చాణక్య"))
        assertFalse(VoiceControl.wake("hey"))
        assertFalse(VoiceControl.wake("chana"))
        assertFalse(VoiceControl.wake("[unk]"))
    }
    @Test fun commands() {
        assertEquals(VoiceControl.Contact("Dad"),VoiceControl.parse("Call Dad"))
        assertEquals(VoiceControl.Contact("Dad"),VoiceControl.parse("Dad ki call chey"))
        assertEquals(VoiceControl.Contact("నాన్న"),VoiceControl.parse("నాన్న కి కాల్ చేయి"))
        assertEquals(VoiceControl.Contact("Dad","On my way"), VoiceControl.parse("WhatsApp Dad message On my way"))
        assertEquals(VoiceControl.Query("music",true,true), VoiceControl.parse("play music on YouTube"))
        assertEquals(VoiceControl.Query("Delhi",false,false), VoiceControl.parse("Chrome Delhi"))
        assertNull(VoiceControl.parse("WhatsApp Dad"))
    }
    @Test fun confirmation() {
        assertTrue(VoiceControl.sendYes("Yes send"))
        assertTrue(VoiceControl.sendYes("అవును పంపు"))
        assertFalse(VoiceControl.sendYes("yes"))
        assertFalse(VoiceControl.sendYes("do not send it"))
    }
}
