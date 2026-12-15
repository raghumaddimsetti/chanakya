package ai.chanakya.astra

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract.CommonDataKinds.Phone
import org.json.JSONObject

object VoiceCalls {
  data class Target(val name: String, val number: String)

  fun names(who: String): List<String> = when (Smart.alias(who)) {
    "nanna" -> listOf("dad","nanna","father","daddy","నాన్న","డాడీ","पापा")
    "amma" -> listOf("mom","amma","mother","mummy","అమ్మ","माँ")
    else -> listOf(Smart.alias(who))
  }

  fun approved(reply: String, elapsed: Long, locked: Boolean): Boolean =
      !locked && elapsed in 0L..15000L && Commands.normalize(reply) in setOf(
          "yes", "yes call", "yes call now", "call now", "confirm call",
          "అవును", "అవును కాల్ చేయి", "కాల్ చేయి", "చేయి", "avunu", "ha call chey",
          "हाँ", "हां", "कॉल करो")

  fun number(value: String): String? =
      Smart.number(value)?.takeIf { it.removePrefix("+").length in 8..15 }

  fun unique(who: String, rows: List<Pair<String,String>>): Target? {
    val aliases = names(who)
    val matched = rows.filter { Routines.key(it.first) in aliases }
    if (matched.isEmpty() || matched.any { number(it.second) == null }) return null
    val only = matched.mapNotNull { number(it.second) }.distinct().singleOrNull() ?: return null
    return Target(matched.first().first, only)
  }

  fun lookup(c: Context, who: String): Target? {
    if (who.isBlank() || Smart.number(who) != null || who.length > 64) return null
    val book = JSONObject(Vault.get(c, "nicknames") ?: "{}")
    val alias = Smart.alias(who)
    if (book.has(alias)) return number(book.optString(alias))?.let { Target(alias, it) }
    if (c.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED)
        return null
    val aliases = names(who)
    val rows = mutableListOf<Pair<String,String>>()
    val where = aliases.joinToString(" OR ") { Phone.DISPLAY_NAME + " = ? COLLATE NOCASE" }
    c.contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
        where, aliases.toTypedArray(), null)?.use { cursor ->
      while (cursor.moveToNext()) {
        if (rows.size == 40) return null
        rows.add(cursor.getString(0).orEmpty() to cursor.getString(1).orEmpty())
      }
    }
    return unique(who, rows)
  }
}
