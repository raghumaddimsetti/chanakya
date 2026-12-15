import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import ai.chanakya.astra.MainActivity;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35, manifest=Config.NONE)
public class LaunchTest {
 @Test public void openHome() {
   try(var controller = Robolectric.buildActivity(MainActivity.class)){
     controller.get().setTheme(android.R.style.Theme_Material_NoActionBar);
     controller.setup();
     check(controller.get());
     controller.pause().stop().restart().start().resume().visible();
     check(controller.get());
     controller.recreate();
     check(controller.get());
   }
 }
 void check(MainActivity a){
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    java.util.ArrayList<android.view.View> views=new java.util.ArrayList<>();
    a.getWindow().getDecorView().findViewsWithText(views,"Tap to speak",1);
    assertFalse(views.isEmpty());
 }
}
