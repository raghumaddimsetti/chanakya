package `in`.chanakya.assistance.wake

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.telephony.PhoneNumberUtils
import `in`.chanakya.assistance.setup.ChanakayaAccessibilityService

internal class DeviceActions(private val service:Service) {
    data class Target(val action:VoiceAction,val name:String,val number:String)
    fun locked()=service.getSystemService(KeyguardManager::class.java).isKeyguardLocked
    private fun allowed(p:String)=service.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED
    fun resolve(action:VoiceAction):Target {
        check(allowed(Manifest.permission.READ_CONTACTS)) { "Allow Contacts first." }
        if(action.kind=="call") check(allowed(Manifest.permission.CALL_PHONE)) { "Allow Phone calls first." }
        require(action.target.length in 1..80 && action.body.length<=400) { "Please use a shorter request." }
        val matches=mutableMapOf<Pair<Long,String>,Target>()
        val columns=arrayOf(Phone.CONTACT_ID,Phone.DISPLAY_NAME,Phone.NUMBER,Phone.NORMALIZED_NUMBER)
        service.contentResolver.query(Phone.CONTENT_URI,columns,
            Phone.DISPLAY_NAME+" = ? COLLATE NOCASE",arrayOf(action.target),null)?.use { cursor ->
            while(cursor.moveToNext()) {
                val name=cursor.getString(1) ?: continue
                if(!name.equals(action.target,true)) continue
                val raw=cursor.getString(2) ?: continue
                if(raw.any { it in "*#,;" }) continue
                val number=cursor.getString(3) ?: PhoneNumberUtils.formatNumberToE164(raw,"IN") ?: continue
                if(!number.matches(Regex("""\+[1-9][0-9]{6,14}"""))) continue
                matches[cursor.getLong(0) to number]=Target(action,name,number)
            }
        }
        check(matches.size==1) { "I need one exact saved name with a single phone number." }
        return matches.values.single()
    }
    private fun launch(intent:Intent) {
        check(!locked())
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val bridge=ChanakayaAccessibilityService.connected
        if(WakeApp.visible!=null) WakeApp.visible?.startActivity(intent)
        else if(bridge!=null) bridge.startActivity(intent)
        else service.startActivity(intent)
    }
    fun execute(t:Target):String {
        check(!locked() && allowed(Manifest.permission.READ_CONTACTS))
        if(t.action.kind=="call") {
            check(allowed(Manifest.permission.CALL_PHONE))
            launch(Intent(Intent.ACTION_CALL,Uri.fromParts("tel",t.number,null)))
            return "Call requested."
        }
        val url=Uri.parse("https://wa.me").buildUpon().appendPath(t.number.drop(1))
            .appendQueryParameter("text",t.action.body).build()
        val bridge=ChanakayaAccessibilityService.connected
        bridge?.arm(t.name,t.action.body)
        try { launch(Intent(Intent.ACTION_VIEW,url).setPackage("com.whatsapp")) }
        catch(e:Exception) { bridge?.clear(); throw e }
        return if(bridge==null) "Review and send in WhatsApp." else "Check WhatsApp for delivery."
    }
    fun search(action:VoiceAction) {
        val video=action.kind=="video"
        val uri=Uri.parse(if(video) "https://www.youtube.com/results" else "https://www.google.com/search")
            .buildUpon().appendQueryParameter(if(video) "search_query" else "q",action.target).build()
        val view=Intent(Intent.ACTION_VIEW,uri).setPackage(if(video) "com.google.android.youtube" else "com.android.chrome")
        if(video) {
            val play=Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                .putExtra(SearchManager.QUERY,action.target).setPackage("com.google.android.youtube")
            if(play.resolveActivity(service.packageManager)!=null) { launch(play); return }
        }
        if(view.resolveActivity(service.packageManager)==null) view.setPackage(null)
        launch(view)
    }
}
