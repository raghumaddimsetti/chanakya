package ai.chanakya.astra

import android.app.*
import android.content.Intent
import android.net.Uri
import android.widget.*
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

class Business7(private val a: Activity, private val refresh: () -> Unit) {
  private val prefs = a.getSharedPreferences("business7", 0)
  private val store by lazy {
    Store7(a) { purchase ->
      val id = uid
      work({ post("verify", JSONObject().put("purchase", purchase)) }) { r ->
        if (id == uid)
            message(
                if (r.optBoolean("active")) "Plus verified. Your second backup slot is available."
                else "No active subscription.")
      }
    }
  }
  private val origin
    get() = store.origin.ifBlank { prefs.getString("server", "").orEmpty() }

  private val uid
    get() = prefs.getString("uid", "").orEmpty()

  private val fields =
      listOf(
          "tasks",
          "notes",
          "expenses",
          "budget6",
          "mission_v3",
          "journal6",
          "project_book",
          "shop8",
          "finance8",
          "career8",
          "flows8")
  private var dialog: AlertDialog? = null
  private var closed = false
  private var pending: String? = null
  private val executor = java.util.concurrent.Executors.newSingleThreadExecutor()

  fun close() {
    closed = true
    dialog?.dismiss()
    store.close()
    executor.shutdown()
  }

  fun hide() {
    dialog?.dismiss()
  }

  private fun message(s: String) {
    if (!closed) Toast.makeText(a, s, Toast.LENGTH_LONG).show()
  }

  private fun choose(title: String, options: List<String>, click: (Int) -> Unit) {
    if (closed) return
    dialog =
        AlertDialog.Builder(a)
            .setTitle(title)
            .setItems(options.toTypedArray()) { _, i -> click(i) }
            .setNegativeButton("Close", null)
            .show()
  }

  private fun ask(title: String, secret: Boolean = false, callback: (String) -> Unit) {
    val field =
        EditText(a).apply {
          isSaveEnabled = false
          importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
          if (secret) inputType = 129
        }
    dialog =
        AlertDialog.Builder(a)
            .setTitle(title)
            .setView(field)
            .setPositiveButton("Continue") { _, _ ->
              val text = field.text.toString()
              field.text.clear()
              if (text.isNotBlank()) callback(text)
            }
            .setNegativeButton("Cancel", null)
            .show()
  }

  private fun <T> work(job: () -> T, done: (T) -> Unit) {
    if (closed) return
    message("Working…")
    executor.execute {
      val result = runCatching { job() }
      a.runOnUiThread {
        if (!closed &&
            !a.isFinishing &&
            !a.getSystemService(KeyguardManager::class.java).isDeviceLocked)
            result.fold(done) { e ->
              message(
                  when (e.message) {
                    "401" -> "Code or session expired. Sign in again."
                    "404" -> "Backup not found."
                    "403" -> "Verify your Plus subscription first."
                    "empty" -> "Create a task or note before backing up."
                    "429" -> "Daily limit reached. Please try again later."
                    "413" -> "Backup exceeds the server limit."
                    else -> "Could not complete. Check connection, server or passphrase."
                  })
            }
      }
    }
  }

  private fun post(op: String, body: JSONObject = JSONObject()): JSONObject {
    val target = Backup7.origin(origin)
    val c = java.net.URL(target + "/api/" + op).openConnection() as HttpsURLConnection
    try {
      c.instanceFollowRedirects = false
      c.connectTimeout = 8000
      c.readTimeout = 25000
      c.requestMethod = "POST"
      c.doOutput = true
      c.setRequestProperty("Content-Type", "application/json")
      if (op != "pair") {
        val session = JSONObject(Vault.get(a, "account7") ?: error("401"))
        check(session.getString("origin") == target && session.getString("uid") == uid)
        c.setRequestProperty("Authorization", "Bearer " + session.getString("token"))
      }
      c.outputStream.use { it.write(body.toString().toByteArray()) }
      check(c.responseCode == 200) { c.responseCode.toString() }
      return JSONObject(
          c.inputStream.bufferedReader().use { reader ->
            val buf = CharArray(8192)
            val out = StringBuilder()
            while (true) {
              val n = reader.read(buf)
              if (n < 0) break
              check(out.length + n <= 5000000)
              out.append(buf, 0, n)
            }
            out.toString()
          })
    } finally {
      c.disconnect()
    }
  }

  fun visit(index: Int) {
    if (!prefs.getBoolean("analytics", false) || uid.isBlank() || closed) return
    val event =
        mapOf(0 to "home", 8 to "chat", 12 to "create", 19 to "life", 2 to "profile")[index]
            ?: return
    val day = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toEpochDay()
    if (prefs.getLong(event, -1) == day) return
    executor.execute {
      runCatching {
        if (prefs.getBoolean("analytics", false)) {
          post("event", JSONObject().put("event", event))
          prefs.edit().putLong(event, day).apply()
        }
      }
    }
  }

  private fun browser(s: String) {
    runCatching { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s))) }
        .onFailure { message("Browser unavailable") }
  }

  val signedIn get() = uid.isNotBlank()
  val configured get() = origin.isNotBlank()

  fun restoreAI(): Boolean {
    if (!signedIn || !prefs.getBoolean("allowAI", false)) return false
    return runCatching {
      val target = Backup7.origin(origin)
      val session = JSONObject(Vault.get(a, "account7") ?: error("Sign in again"))
      check(session.getString("origin") == target && session.getString("uid") == uid)
      val token = session.getString("token")
      check(token.isNotBlank())
      val next = Brain.Session(token, target + "/api", "managed")
      if (Brain.session != next) Brain.session = next
      true
    }.getOrDefault(false)
  }

  fun disconnectAI() {
    prefs.edit().remove("allowAI").apply()
    Brain.session = Brain.Session()
    Thread { Brain.clear() }.start()
    refresh()
  }

  fun enableAI() {
    if (!signedIn) return menu()
    choose("Allow Chanakya and Google Gemini to process your questions, voice transcripts, recent chat, saved AI preferences, memories and selected photos? Turn off anytime in Chat.",
        listOf("Allow cloud AI", "Keep offline")) { choice ->
      if (choice == 0) {
        prefs.edit().putBoolean("allowAI", true).apply()
        if (!restoreAI()) message("Please sign out and sign in again.")
        refresh()
      } else disconnectAI()
    }
  }

  fun policy(delete: Boolean = false) {
    val base = runCatching { Backup7.origin(origin) }.getOrNull() ?: return
    browser(base + if (delete) "/delete-account" else "/privacy")
  }

  fun reportAI() {
    if (!signedIn) return menu()
    ask("Describe the harmful response or paste a short excerpt. Omit personal details. Up to 1,500 characters.") { input ->
      if (input.length > 1500) {
        message("Please shorten the report to 1,500 characters.")
        return@ask
      }
      choose("Send this description and your account ID for review? No chat, images or audio are attached.",
          listOf("Send report")) {
        work({ post("report", JSONObject().put("detail", input.trim())) }) {
          message("Report received. Thank you.")
        }
      }
    }
  }

  fun usage() {
    work({ post("usage") }) { u ->
      val title = u.getString("plan") + "  •  " + u.getString("day") +
          (if (u.optBoolean("ready")) "" else "  •  AI unavailable")
      choose(title, listOf(
          "AI requests   " + u.getInt("used") + " / " + u.getInt("limit"),
          "Photos   " + u.getInt("images") + " / " + u.getInt("photoLimit"),
          "Resets at midnight IST • forwarded attempts count",
          "Account & Plus")) { if (it == 3) Advanced.unlock(a, 170) }
    }
  }

  fun signIn() {
    if (signedIn || !configured) return
    runCatching {
      val target = Backup7.origin(origin)
      val bytes = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
      val verifier = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
      val challenge = java.security.MessageDigest.getInstance("SHA-256")
          .digest(verifier.toByteArray()).joinToString("") { "%02x".format(it) }
      Vault.put(a, "login10", JSONObject().put("origin", target).put("verifier", verifier)
          .put("until", System.currentTimeMillis() + 780000L).toString())
      browser(target + "/login?challenge=" + challenge)
    }.onFailure { message("Unable to start sign-in. Check your device lock and server setup.") }
  }

  fun enterCode() {
    ask("Enter the code from Google sign-in", true) { pair(it.trim()) }
  }

  fun finishLogin(uri: Uri?) {
    if (uri == null || uri.scheme != "chanakyaastra" || uri.host != "signin" || !uri.isHierarchical) return
    pair(uri.getQueryParameter("code").orEmpty())
  }

  private var pairing = false
  private fun pair(code: String) {
    if (signedIn || pairing) return
    val target = origin
    val pending = runCatching { JSONObject(Vault.get(a, "login10") ?: return@runCatching null) }.getOrNull()
    if (!code.matches(Regex("[a-f0-9]{20}")) || pending == null ||
        pending.optString("origin") != target || pending.optLong("until") < System.currentTimeMillis()) {
      message("Start a new sign-in from Chat.")
      return
    }
    pairing = true
    work({
      try {
        post("pair", JSONObject().put("code", code).put("verifier", pending.getString("verifier")))
      } finally { a.runOnUiThread { pairing = false } }
    }) { data ->
      if (origin == target && !signedIn) runCatching {
        val user = data.getString("uid")
        Vault.put(a, "account7", data.put("origin", target).toString())
        Vault.remove(a, "login10")
        prefs.edit().putString("uid", user).putBoolean("analytics", false).apply()
        refresh()
        enableAI()
        PermissionOnboarding.afterLogin(a)
      }.onFailure { message("Account storage unavailable") }
    }
  }

  fun menu() {
    if (uid.isEmpty()) {
      val options = mutableListOf("Encrypted file backup", "Restore encrypted file")
      if (origin.isNotEmpty())
          options.addAll(listOf("Google sign-in in browser", "Enter login code"))
      if (store.origin.isEmpty()) options.add("Set trusted HTTPS server")
      choose(
          if (origin.isBlank()) "Local mode • no account server configured"
          else "Account • " + origin,
          options) {
            when (it) {
              0 -> backup(false, "file")
              1 ->
                  runCatching {
                        a.startActivityForResult(
                            Intent(Intent.ACTION_OPEN_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("*/*"),
                            172)
                      }
                      .onFailure { message("File picker unavailable") }
              2 -> if (configured) signIn() else configure()
              3 -> enterCode()
              else -> configure()
            }
          }
      return
    }
    val enabled = prefs.getBoolean("analytics", false)
    choose(
        "Account   •   " + uid.take(8),
        listOf(
            "Back up to cloud",
            "Restore cloud backup",
            "Astra Plus • AI quota & backup",
            "Usage analytics • " + if (enabled) "On" else "Off",
            "Delete cloud backups",
            "Sign out",
            "Delete cloud account",
            "Encrypted file backup",
            "Invite & rewards")) {
          when (it) {
            0 -> backup(false, "main")
            1 -> backup(true, "main")
            2 ->
                choose(
                    "Plus • monthly, billed through Play",
                    listOf(
                        "View subscription",
                        "Restore purchases",
                        "Manage in Google Play",
                        "Save second backup",
                        "Restore second backup")) {
                      when (it) {
                        0,
                        1 -> store.start(uid, it == 0)
                        2 -> browser("https://play.google.com/store/account/subscriptions")
                        3 -> backup(false, "extra")
                        else -> backup(true, "extra")
                      }
                    }
            3 ->
                choose(
                    "Send account-linked tab names and UTC days only. Turn off to stop collection and request deletion.",
                    listOf(if (enabled) "Stop and erase" else "Enable")) {
                      prefs.edit().putBoolean("analytics", !enabled).apply()
                      if (enabled) work({ post("optout") }) { message("Usage data erased") }
                      else message("Analytics enabled")
                    }
            4 ->
                choose("Delete both cloud snapshots?", listOf("Delete")) {
                  work({ post("erase") }) { message("Backups deleted") }
                }
            5 -> logout()
            6 ->
                choose(
                    "Erase account, analytics and backups? Local records remain. Cancel Play renewal separately.",
                    listOf("Erase cloud account")) {
                      work({ post("delete") }) {
                        clear()
                        message("Cloud account removed")
                      }
                    }
            7 -> backup(false, "file")
            8 -> rewards8()
          }
        }
  }

  private fun rewards8() {
    work({ post("invite") }) { r ->
      val code = r.getString("code")
      val count = r.getInt("count")
      choose(
          "Invite code   " +
              code +
              "\nAccepted • " +
              count +
              "\n" +
              if (count > 0) "Community supporter badge unlocked"
              else "Earn a supporter badge after one accepted invitation.",
          listOf("Share invite", "Apply one invite code")) {
            if (it == 0)
                a.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(
                                Intent.EXTRA_TEXT,
                                "Join me on Chanakya Astra X. Invitation code " + code),
                        "Share invite"))
            else
                ask("Friend’s invitation code") { v ->
                  work({ post("redeem", JSONObject().put("code", v.trim())) }) {
                    message("Invite accepted")
                  }
                }
          }
    }
  }

  private fun configure() {
    ask("Your trusted account server • HTTPS origin only") { s ->
      runCatching {
            val base = Backup7.origin(s)
            prefs.edit().putString("server", base).apply()
            menu()
          }
          .onFailure { message("Enter an HTTPS origin without a path") }
    }
  }

  private fun clear() {
    disconnectAI()
    Vault.remove(a, "account7")
    prefs.edit().clear().apply()
    refresh()
  }

  private fun logout() {
    disconnectAI()
    executor.execute {
      val ok = runCatching { post("logout") }.isSuccess
      a.runOnUiThread {
        clear()
        message(
            if (ok) "Signed out"
            else "Signed out locally. Server session expires within seven days.")
      }
    }
  }

  private fun backup(restore: Boolean, slot: String, file: String? = null) {
    val title =
        if (restore) "Enter backup passphrase"
        else
            "Tasks, notes, expenses, budget, mission, timeline, projects, business, income, career and routines. Excludes library and call notes. Replaces the selected snapshot. Use 12+ characters. Lost passwords cannot be reset."
    ask(title, true) { pass ->
      if (pass.length < 12) {
        message("Use at least 12 characters")
        return@ask
      }
      if (restore) {
        work({
          val encrypted =
              file ?: post("restore", JSONObject().put("slot", slot)).getString("payload")
          val data = JSONObject(Backup7.open(encrypted, pass.toCharArray()))
          check(data.getInt("version") == 1)
          data
        }) { data ->
          val available = fields.filter { data.has(it) }
          if (available.isEmpty()) message("No records")
          else
              choose("Select one category to replace", available) { i ->
                val key = available[i]
                choose("Overwrite existing " + key + " on this phone?", listOf("Restore")) {
                  runCatching { Vault.put(a, key, data.getString(key)) }
                      .onSuccess { message("Restored " + key) }
                      .onFailure { message("Restore failed") }
                }
              }
        }
      } else
          ask("Confirm passphrase", true) { repeat ->
            if (pass != repeat) message("Passphrases differ")
            else
                work({
                  val data = JSONObject().put("version", 1)
                  fields.forEach { k -> Vault.get(a, k)?.let { data.put(k, it) } }
                  check(data.length() > 1) { "empty" }
                  val value = Backup7.seal(data.toString(), pass.toCharArray())
                  check(value.length < 3900000) { "413" }
                  if (slot != "file")
                      post("backup", JSONObject().put("slot", slot).put("payload", value))
                  value
                }) { value ->
                  if (slot == "file") {
                    pending = value
                    runCatching {
                          a.startActivityForResult(
                              Intent(Intent.ACTION_CREATE_DOCUMENT)
                                  .setType("application/octet-stream")
                                  .putExtra(Intent.EXTRA_TITLE, "Chanakya.astra"),
                              171)
                        }
                        .onFailure {
                          pending = null
                          message("Picker unavailable")
                        }
                  } else message("Encrypted backup saved")
                }
          }
    }
  }

  fun result(code: Int, uri: Uri?) {
    val value = pending
    pending = null
    if (uri == null) return
    if (code == 171) {
      if (value == null) message("Please retry")
      else
          work({
            requireNotNull(a.contentResolver.openOutputStream(uri, "wt")).use {
              it.write(value.toByteArray())
            }
          }) {
            message("Backup exported")
          }
    } else
        work({
          requireNotNull(a.contentResolver.openInputStream(uri)).bufferedReader().use { r ->
            val out = StringBuilder()
            val b = CharArray(8192)
            while (true) {
              val n = r.read(b)
              if (n < 0) break
              check(out.length + n < 4000000)
              out.append(b, 0, n)
            }
            out.toString()
          }
        }) {
          backup(true, "file", it)
        }
  }
}
