package ai.chanakya.astra
import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.widget.*
import android.view.Gravity
import android.Manifest
class MainActivity: Activity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
 val layout=LinearLayout(this).apply { orientation=1; gravity=Gravity.CENTER; setPadding(36,36,36,36); setBackgroundColor(Color.rgb(9,19,34)) }
 fun label(s:String,size:Float)=TextView(this).apply { text=s; textSize=size; gravity=Gravity.CENTER; setTextColor(Color.rgb(232,199,132)); layout.addView(this) }
 label("CHANAKYA",32f); label("ASTRA X 6 • Voice assistant",16f); label("◉",110f); label("Your voice. Your intelligence.",20f)
 val langs=arrayOf("English","Telugu","Hindi"); val codes=arrayOf("en-IN","te-IN","hi-IN")
 val prefs=getSharedPreferences("settings",0)
 Brain.preference=try{Vault.get(this,"ai_preference").orEmpty()}catch(e:Exception){""}
 val spinner=Spinner(this); spinner.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,langs); spinner.setSelection(codes.indexOf(prefs.getString("language","en-IN")).coerceAtLeast(0)); layout.addView(spinner)
 label("Experimental voice standby. After activation, spoken commands may be sent to Gemini if connected.",14f)
 val relation=Spinner(this);val roles=arrayOf("Friend","Brother","Sister","Mentor","Respectful elder");relation.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,roles);relation.setSelection(roles.indexOf(prefs.getString("relationship","Friend")).coerceAtLeast(0));layout.addView(relation)
 val key=EditText(this).apply{hint="Personal Gemini API key (session only)";inputType=129};layout.addView(key)
 val model=EditText(this).apply{setText(Brain.model);hint="Gemini model ID"};layout.addView(model)
 layout.addView(Button(this).apply{text="Connect AI for this session";setOnClickListener{Brain.key=key.text.toString().trim();Brain.model=model.text.toString().trim();key.text.clear();Toast.makeText(this@MainActivity,"Key set; connection verified on first request",Toast.LENGTH_LONG).show()}})
 layout.addView(Button(this).apply{text="Clear AI conversation";setOnClickListener{Thread{Brain.clear()}.start()}})
 layout.addView(Button(this).apply{text="Unlock private tasks and notes";setOnClickListener{Advanced.unlock(this@MainActivity)}})
 layout.addView(Button(this).apply{text="Delete saved tasks";setOnClickListener{Vault.remove(this@MainActivity,"tasks");getSharedPreferences("tasks",0).edit().clear().apply()}})

 layout.addView(Button(this).apply{text="Delete private notes";setOnClickListener{Vault.remove(this@MainActivity,"notes")}})
 layout.addView(Button(this).apply{text="Emergency and scam help";setOnClickListener{android.app.AlertDialog.Builder(this@MainActivity).setTitle("Safety").setMessage("Emergency: 112. Financial cyber fraud: 1930. Never share OTP or PIN.").setPositiveButton("Open dialer 1930"){_,_->startActivity(Intent(Intent.ACTION_DIAL,android.net.Uri.parse("tel:1930")))}.setNegativeButton("Close",null).show()}})
 layout.addView(Button(this).apply{text="Analyze photo or screenshot with AI";setOnClickListener{android.app.AlertDialog.Builder(this@MainActivity).setMessage("The selected image will be sent to Gemini for analysis. Continue only if you have permission to share it.").setPositiveButton("Choose image"){_,_->Advanced.pick(this@MainActivity)}.setNegativeButton("Cancel",null).show()}})
 layout.addView(Button(this).apply{text="Capture photo for AI";setOnClickListener{android.app.AlertDialog.Builder(this@MainActivity).setMessage("Capture a photo and send it to Gemini? Only photograph content you may share.").setPositiveButton("Continue"){_,_->try{Extensions.camera(this@MainActivity)}catch(e:Exception){Toast.makeText(this@MainActivity,"Camera unavailable",Toast.LENGTH_LONG).show()}}.setNegativeButton("Cancel",null).show()}})
 layout.addView(Button(this).apply{text="Open smart home dashboard";setOnClickListener{try{Extensions.home(this@MainActivity)}catch(e:Exception){Toast.makeText(this@MainActivity,"Browser unavailable",Toast.LENGTH_LONG).show()}}})
 layout.addView(Button(this).apply{text="Save AI preference (encrypted)";setOnClickListener{val field=EditText(this@MainActivity);android.app.AlertDialog.Builder(this@MainActivity).setTitle("Preference for future AI requests").setMessage("This preference will be sent to Gemini with your questions. Do not enter secrets.").setView(field).setPositiveButton("Save"){_,_->try{val v=AgentPolicy.memory(field.text.toString());Vault.put(this@MainActivity,"ai_preference",v);Brain.preference=v}catch(e:Exception){Toast.makeText(this@MainActivity,"Storage unavailable",Toast.LENGTH_LONG).show()}}.setNegativeButton("Cancel",null).show()}})
 layout.addView(Button(this).apply{text="Clear AI preference";setOnClickListener{Vault.remove(this@MainActivity,"ai_preference");Brain.preference=""}})
 layout.addView(Button(this).apply { text="Enable voice standby"; setOnClickListener { prefs.edit().putString("language",codes[spinner.selectedItemPosition]).putString("relationship",roles[relation.selectedItemPosition]).apply(); if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),1) else startVoice() } })
 layout.addView(Button(this).apply { text="Stop microphone"; setOnClickListener { stopService(Intent(this@MainActivity,VoiceService::class.java)) } }); setContentView(ScrollView(this).apply{addView(layout)}); if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),2)
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(resultCode!=RESULT_OK)return
 if(requestCode==81){val msg=try{Brain.local(this,"list tasks")+"\n\n"+Brain.local(this,"recall notes")}catch(e:Exception){"Private storage unavailable"};android.app.AlertDialog.Builder(this).setTitle("Private memory").setMessage(msg).setPositiveButton("Close",null).show()}
 if(requestCode in 82..83 && data!=null){val lang=getSharedPreferences("settings",0).getString("language","en-IN")?:"en-IN";Thread{val reply=try{Brain.ask("Describe this image and explain any visible text. State uncertainty.",lang,"Friend",if(requestCode==83) Extensions.thumbnail(data) else Advanced.image(this,data))}catch(e:Exception){"Image analysis failed. Check connection and AI settings."};runOnUiThread{if(!isFinishing)android.app.AlertDialog.Builder(this).setTitle("Vision analysis").setMessage(reply).setPositiveButton("Close",null).show()}}.start()}
 }
 private fun startVoice(){ startForegroundService(Intent(this,VoiceService::class.java)) }
 override fun onRequestPermissionsResult(r:Int,p:Array<out String>,g:IntArray){ super.onRequestPermissionsResult(r,p,g); if(r==1 && g.firstOrNull()==PackageManager.PERMISSION_GRANTED) startVoice() }
}
