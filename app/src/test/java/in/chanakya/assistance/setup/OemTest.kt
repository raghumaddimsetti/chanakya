package `in`.chanakya.assistance.setup
import org.junit.Assert.*
import org.junit.Test

class OemTest {
    @Test fun manufacturerAndBrand() {
        assertEquals(Oem.XIAOMI, Oem.detect("unknown","POCO"))
        assertEquals(Oem.VIVO, Oem.detect("vivo","iQOO"))
        assertEquals(Oem.OPPO, Oem.detect("OPPO","OPPO"))
        assertEquals(Oem.REALME, Oem.detect("OPPO"," realme "))
        assertNull(Oem.detect("Samsung","Samsung"))
    }
}
