package `in`.chanakya.assistance.guard

import android.content.*
import android.provider.Telephony

class FakeSmsReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        if(intent.action!=Telephony.Sms.Intents.SMS_RECEIVED_ACTION ||
            !context.getSharedPreferences("shield3",0).getBoolean("sms",false)) return
        val flagged=runCatching {
            Telephony.Sms.Intents.getMessagesFromIntent(intent).filterNotNull()
                .groupBy { it.originatingAddress.orEmpty() }.any { (from,parts) ->
                    ShieldRules.fake(from,parts.joinToString("") { it.messageBody.orEmpty() })
                }
        }.getOrDefault(false)
        if(!flagged) return
        val pending=goAsync()
        ShieldAlerts.warn(context,731,"Suspected FAKE SMS • verify the sender",ShieldAlerts.SMS) { pending.finish() }
    }
}
