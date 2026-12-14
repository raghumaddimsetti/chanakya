package ai.chanakya.astra

import android.app.*
import android.content.Intent
import android.provider.CallLog.Calls
import android.provider.Telephony.Sms
import android.widget.Toast
import java.util.Date

class PhoneDesk(private val host: Activity, val select: (String, Boolean, Long) -> Unit) {
  data class Entry(val sender: String, val time: Long, val kind: String, val id: Long)

  private var dialog: AlertDialog? = null
  private var generation = 0

  fun hide() {
    generation++
    dialog?.dismiss()
    dialog = null
  }

  private fun launch(intent: Intent) {
    try {
      host.startActivity(intent)
    } catch (e: Exception) {
      Toast.makeText(host, "No compatible phone app found.", Toast.LENGTH_LONG).show()
    }
  }

  fun open(sms: Boolean) {
    if (sms)
        launch(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING))
    else
        try {
          host.startActivity(Intent(Intent.ACTION_VIEW).setType(Calls.CONTENT_TYPE))
        } catch (e: Exception) {
          launch(Intent(Intent.ACTION_DIAL))
        }
  }

  fun fallback(sms: Boolean) {
    dialog =
        AlertDialog.Builder(host)
            .setTitle("History unavailable")
            .setMessage(
                "Android may restrict this permission. You can check the original app directly.")
            .setPositiveButton(if (sms) "Open Messages" else "Open Phone") { _, _ -> open(sms) }
            .setNegativeButton("Close", null)
            .show()
  }

  private fun read(sms: Boolean): List<Entry> {
    val uri = if (sms) Sms.Inbox.CONTENT_URI else Calls.CONTENT_URI
    val cols =
        if (sms) arrayOf(Sms.ADDRESS, Sms.DATE, Sms.READ, "_id")
        else arrayOf(Calls.NUMBER, Calls.DATE, Calls.TYPE)
    val entries = mutableListOf<Entry>()
    requireNotNull(host.contentResolver.query(uri, cols, null, null, "date DESC")).use { cursor ->
      while (entries.size < 30 && cursor.moveToNext()) {
        val type = cursor.getInt(2)
        val kind =
            if (sms) {
              if (type == 0) "Unread" else "Read"
            } else
                when (type) {
                  Calls.MISSED_TYPE -> "Missed"
                  Calls.OUTGOING_TYPE -> "Outgoing"
                  Calls.INCOMING_TYPE -> "Incoming"
                  Calls.REJECTED_TYPE -> "Rejected"
                  else -> "Other"
                }
        entries.add(
            Entry(
                cursor.getString(0)?.take(60) ?: "Unknown",
                cursor.getLong(1),
                kind,
                if (sms) cursor.getLong(3) else -1L))
      }
    }
    return entries
  }

  fun show(sms: Boolean) {
    val id = ++generation
    Thread {
          val result = runCatching { read(sms) }.getOrNull()
          host.runOnUiThread {
            if (host.isFinishing || host.isDestroyed || id != generation) return@runOnUiThread
            if (result == null) {
              fallback(sms)
              return@runOnUiThread
            }
            val label = if (sms) "Unread" else "Missed"
            fun list(filtered: Boolean) {
              val rows = result.filter { !filtered || it.kind == label }
              val builder =
                  AlertDialog.Builder(host)
                      .setTitle(
                          if (filtered) "$label • " + rows.size
                          else "Recent " + (if (sms) "SMS" else "calls") + " • " + rows.size)
              if (rows.isEmpty()) builder.setMessage("No matching entries.")
              else
                  builder.setItems(
                      rows
                          .map {
                            it.kind +
                                " (" +
                                rows.count { r -> r.sender == it.sender } +
                                " from sender) · " +
                                it.sender +
                                "\n" +
                                java.text.DateFormat.getDateTimeInstance(2, 3).format(Date(it.time))
                          }
                          .toTypedArray()) { _, i ->
                        select(rows[i].sender, sms, rows[i].id)
                      }
              dialog =
                  builder
                      .setNeutralButton(if (filtered) "All" else "$label only") { _, _ ->
                        list(!filtered)
                      }
                      .setPositiveButton(if (sms) "Messages" else "Phone") { _, _ -> open(sms) }
                      .setNegativeButton("Close", null)
                      .show()
            }
            list(true)
          }
        }
        .start()
  }
}
