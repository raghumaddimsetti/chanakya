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
 @Test public void localCalculation() {
   try(var controller = Robolectric.buildActivity(MainActivity.class)){
     controller.get().setTheme(android.R.style.Theme_Material_NoActionBar);
     controller.setup();
     MainActivity a=controller.get();
     find(a,"Chat").performClick();
     android.widget.EditText field=(android.widget.EditText)find(a,"Type a local command");
     field.setText("25 × 45");
     find(a,"Run").performClick();
     assertNotNull(find(a,"1125"));
   }
 }
 android.view.View find(MainActivity a,String label){
    java.util.ArrayList<android.view.View> views=new java.util.ArrayList<>();
    views.add(a.getWindow().getDecorView());
    for(int i=0;i<views.size();i++){
       android.view.View v=views.get(i);
       if(v instanceof android.view.ViewGroup){
         android.view.ViewGroup group=(android.view.ViewGroup)v;
         for(int j=0;j<group.getChildCount();j++) views.add(group.getChildAt(j));
       }
       if(!(v instanceof android.widget.TextView)) continue;
       android.widget.TextView t=(android.widget.TextView)v;
       if(label.equals(t.getText().toString()) || label.equals(t.getHint())) return v;
    }
    throw new AssertionError(label);
 }
 void check(MainActivity a){
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    java.util.ArrayList<android.view.View> views=new java.util.ArrayList<>();
    a.getWindow().getDecorView().findViewsWithText(views,"Tap to speak",1);
    assertFalse(views.isEmpty());
 }
}
