package `in`.chanakya.assistance.wake
import org.junit.Assert.*
import org.junit.Test
class VoiceCommandsTest {
    @Test fun wakeAndCommands() {
        assertTrue(VoiceCommands.wake("hey chanakaya"))
        assertTrue(VoiceCommands.wake("chanakya"))
        assertTrue(VoiceCommands.wake("chana kaya"))
        assertFalse(VoiceCommands.wake("[unk]"))
        assertFalse(VoiceCommands.wake("good morning"))
        assertEquals(VoiceAction("call","Amma"),VoiceCommands.parse("Amma ki call cheyi"))
        assertEquals(VoiceAction("wa","Ravi","I am home"),VoiceCommands.parse("WhatsApp Ravi saying I am home"))
        assertEquals(VoiceAction("web","weather"),VoiceCommands.parse("search weather on Chrome"))
        assertEquals(VoiceAction("video","music"),VoiceCommands.parse("play music on YouTube"))
        assertNull(VoiceCommands.parse("WhatsApp Ravi"))
        assertFalse(VoiceCommands.confirmed("do not confirm"))
        assertTrue(VoiceCommands.confirmed("confirm"))
    }
}
