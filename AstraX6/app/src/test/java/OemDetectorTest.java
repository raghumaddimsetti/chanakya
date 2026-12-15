import ai.chanakya.astra.OemDetector;
import org.junit.Test;
import static org.junit.Assert.*;

public class OemDetectorTest {
    @Test public void recognizesAliasesAndSharedManufacturers() {
        OemDetector detector = OemDetector.INSTANCE;
        assertEquals("Xiaomi", detector.identify("unknown", "POCO"));
        assertEquals("Xiaomi", detector.identify("XIAOMI", "redmi"));
        assertEquals("Realme", detector.identify("OPPO", "realme"));
        assertEquals("Vivo", detector.identify("vivo", "iQOO"));
        assertEquals("Oppo", detector.identify("OPPO", "oppo"));
        assertNull(detector.identify("Google", "Pixel"));
    }
}
