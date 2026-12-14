package `in`.chanakya.assistance.safety

import android.content.Intent
import android.net.Uri

enum class SafetyLine(private val number: String) {
    TELE_MANAS("14416"),
    CYBER_CRIME("1930");

    fun dialIntent() = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
}

const val SMS_CANCEL_WINDOW_MS = 10_000L
