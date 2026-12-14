package ai.chanakya.astra

import android.app.Activity

class Store7(private val a: Activity, verify: (String) -> Unit) {
  val origin = ""

  fun start(uid: String, buy: Boolean) {
    android.widget.Toast.makeText(a, "Subscriptions require the Google Play build.", 1).show()
  }

  fun close() {}
}
