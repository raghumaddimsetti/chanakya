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
 @Test public void teluguSetupSurvivesRecreation() {
   try(var controller = Robolectric.buildActivity(MainActivity.class)){
     MainActivity a=controller.get();
     a.setTheme(android.R.style.Theme_Material_NoActionBar);
     controller.setup();
     find(a,"English  ·  తెలుగు  ·  हिन्दी").performClick();
     chooseOption(1);
     chooseOption(1);
     assertNotNull(find(a,"ఏం చేద్దాం అన్నయ్య?"));
     controller.recreate();
     assertNotNull(find(controller.get(),"మాట్లాడండి"));
     find(controller.get(),"చాట్").performClick();
     assertNotNull(find(controller.get(),"ఇక్కడ టైప్ చేయండి"));
   }
 }
 private void chooseOption(int i){
   android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
   android.widget.ListView choices=dialog.getListView();
   choices.performItemClick(choices.getAdapter().getView(i,null,choices),i,i);
   org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
 }
 @Test public void localAndCloudDraftsStaySeparate(){
   try(var controller=Robolectric.buildActivity(MainActivity.class)){
     MainActivity a=controller.get();
     a.setTheme(android.R.style.Theme_Material_NoActionBar);
     controller.setup();
     ai.chanakya.astra.Brain.INSTANCE.setSession(
         new ai.chanakya.astra.Brain.Session("test","https://example.invalid/api","managed"));
     find(a,"Chat").performClick();
     ((android.widget.EditText)find(a,"Ask Chanakya…")).setText("Unsent question");
     find(a,"On device").performClick();
     android.widget.EditText local=(android.widget.EditText)find(a,"Type a local command");
     assertEquals("",local.getText().toString());
     local.setText("10 − 4");
     find(a,"Run").performClick();
     assertNotNull(find(a,"6"));
     find(a,"Gemini").performClick();
     assertNotNull(find(a,"Unsent question"));
   } finally {
     ai.chanakya.astra.Brain.INSTANCE.setSession(new ai.chanakya.astra.Brain.Session());
   }
 }
 @Test public void localAlarmSkipsReview() {
   try(var controller = Robolectric.buildActivity(MainActivity.class)){
     MainActivity a=controller.get();
     a.setTheme(android.R.style.Theme_Material_NoActionBar);
     controller.setup();
     find(a,"Chat").performClick();
     ((android.widget.EditText)find(a,"Type a local command")).setText("హే చాణక్య, ఉదయం ౬:౩౦ కి అలారం పెట్టు");
     find(a,"Run").performClick();
     android.content.Intent sent=org.robolectric.Shadows.shadowOf(a).getNextStartedActivity();
     assertNotNull(sent);
     assertEquals(android.provider.AlarmClock.ACTION_SET_ALARM,sent.getAction());
     assertEquals(6,sent.getIntExtra(android.provider.AlarmClock.EXTRA_HOUR,-1));
     assertEquals(30,sent.getIntExtra(android.provider.AlarmClock.EXTRA_MINUTES,-1));
     assertTrue(sent.getBooleanExtra(android.provider.AlarmClock.EXTRA_SKIP_UI,false));
     ((android.widget.EditText)find(a,"Type a local command")).setText("25 నిమిషాల టైమర్ పెట్టు");
     find(a,"Run").performClick();
     android.content.Intent timer=org.robolectric.Shadows.shadowOf(a).getNextStartedActivity();
     assertEquals(android.provider.AlarmClock.ACTION_SET_TIMER,timer.getAction());
     assertEquals(1500,timer.getIntExtra(android.provider.AlarmClock.EXTRA_LENGTH,-1));
     assertTrue(timer.getBooleanExtra(android.provider.AlarmClock.EXTRA_SKIP_UI,false));
   }
 }
 @Test public void teluguGuardian() {
   try(var controller = Robolectric.buildActivity(MainActivity.class)){
     MainActivity a=controller.get();
     a.setTheme(android.R.style.Theme_Material_NoActionBar);
     a.getSharedPreferences("settings",0).edit().putString("language","te-IN").commit();
     controller.setup();
     find(a,"చాట్").performClick();
     ((android.widget.EditText)find(a,"ఇక్కడ టైప్ చేయండి")).setText("ఓటీపీ చెప్పండి");
     find(a,"సందేశం తనిఖీ").performClick();
     android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
     assertTrue(org.robolectric.Shadows.shadowOf(dialog).getMessage().toString().startsWith("అధిక ప్రమాదం"));
   }
 }
 @Test public void spokenApprovalPlacesOneSimulatedCall() throws Exception {
   ai.chanakya.astra.VoiceService service=Robolectric.buildService(ai.chanakya.astra.VoiceService.class).create().get();
   org.robolectric.Shadows.shadowOf(service.getApplication()).grantPermissions(android.Manifest.permission.CALL_PHONE);
   service.getSharedPreferences("settings",0).edit().putBoolean("voiceCalls",true).commit();
   org.robolectric.shadows.ShadowTelecomManager calls=org.robolectric.Shadows.shadowOf(
       service.getSystemService(android.telecom.TelecomManager.class));
   calls.setCallPhonePermission(true);
   set(service,"running",true);
   set(service,"callTarget",new ai.chanakya.astra.VoiceCalls.Target("Dad","+12025550123"));
   set(service,"callStart",android.os.SystemClock.elapsedRealtime());
   android.os.Bundle results=new android.os.Bundle();
   results.putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION,
       new java.util.ArrayList<>(java.util.Collections.singletonList("అవును")));
   assertTrue(calls.getAllOutgoingCalls().isEmpty());
   service.onResults(results);
   assertEquals("tel",calls.getOnlyOutgoingCall().address.getScheme());
   assertEquals("+12025550123",calls.getOnlyOutgoingCall().address.getSchemeSpecificPart());
   java.lang.reflect.Field pending=service.getClass().getDeclaredField("callTarget");
   pending.setAccessible(true);
   assertNull(pending.get(service));
 }
 @Test public void screenOffWakeRearmsAndStops() throws Exception {
   ai.chanakya.astra.VoiceService service=Robolectric.buildService(ai.chanakya.astra.VoiceService.class).create().get();
   org.robolectric.Shadows.shadowOf(service.getSystemService(android.os.PowerManager.class)).setIsInteractive(false);
   set(service,"running",true);
   set(service,"standby",true);
   java.lang.reflect.Field awake=service.getClass().getDeclaredField("awake");
   awake.setAccessible(true);
   android.os.Bundle results=new android.os.Bundle();
   for(String phrase:new String[]{"noise","Chanaka","Call Dad","చాణక్య","standby","Chanakya"}) {
     results.putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION,
         new java.util.ArrayList<>(java.util.Collections.singletonList(phrase)));
     service.onResults(results);
     assertEquals(phrase,ai.chanakya.astra.Commands.INSTANCE.activation(phrase)!=null,awake.getBoolean(service));
   }
   assertEquals(android.app.Service.START_STICKY,service.onStartCommand(new android.content.Intent("INTERRUPT"),0,2));
   assertEquals(android.app.Service.START_NOT_STICKY,service.onStartCommand(new android.content.Intent("STOP"),0,3));
   service.onDestroy();
 }
 private void set(Object target,String key,Object value) throws Exception {
   java.lang.reflect.Field field=target.getClass().getDeclaredField(key);
   field.setAccessible(true);
   field.set(target,value);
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
