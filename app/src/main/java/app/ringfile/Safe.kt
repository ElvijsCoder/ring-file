package app.ringfile

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

private val Kept = listOf("days", "training", "body", "books", "spirit", "reminders", "health", "mine")

private fun prefs(c: Context, name: String) = c.getSharedPreferences(name, Context.MODE_PRIVATE)

private fun collect(c: Context): Backup {
    val settings = Kept.associateWith { name ->
        prefs(c, name).all.entries.mapNotNull { (key, value) -> value?.let { key to (it as Any) } }.toMap()
    }
    val files = c.filesDir.listFiles().orEmpty().filter { safeFileName(it.name) }.associate { it.name to it.readBytes() }
    return Backup(settings, files)
}

private fun restore(c: Context, backup: Backup) {
    // pictures first, so nothing points at a missing one
    backup.files.forEach { (name, data) -> File(c.filesDir, name).writeBytes(data) }
    Kept.forEach { name ->
        val editor = prefs(c, name).edit().clear()
        backup.prefs[name].orEmpty().forEach { (key, value) ->
            when (value) {
                is String -> editor.putString(key, value)
                is Int -> editor.putInt(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Float -> editor.putFloat(key, value)
                is Long -> editor.putLong(key, value)
                is Set<*> -> editor.putStringSet(key, value.map { it as String }.toSet())
            }
        }
        editor.commit()
    }
    c.filesDir.listFiles().orEmpty().filter { safeFileName(it.name) && it.name !in backup.files }.forEach { it.delete() }
}

private fun write(c: Context, uri: Uri, locker: Locker) {
    // sealed fully before the file is touched; "wt" replaces last week's
    val sealed = seal(locker, collect(c))
    c.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(sealed) }
    prefs(c, "backup").edit().putString("last", LocalDate.now().toString()).putString("auto", LocalDate.now().toString())
        .remove("failed").apply()
}

/** Called when the app opens: once a week, writes over the file you chose. */
// ponytail: one rolling file, and only while the app is opened; keep several if one ever goes bad
fun autoBackup(c: Context) {
    val p = prefs(c, "backup")
    val uri = p.getString("uri", null) ?: return
    if (!backupDue(p.getString("auto", null)?.let(LocalDate::parse), LocalDate.now())) return
    runCatching {
        val base = java.util.Base64.getDecoder()
        write(c, Uri.parse(uri), Locker(base.decode(p.getString("salt", "")), base.decode(p.getString("key", ""))))
    }.onFailure { p.edit().putBoolean("failed", true).apply() }
}

/** Save everything to one locked file wherever you choose, or put it back. */
@Composable
fun BackupSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<Backup?>(null) }

    fun work(message: String, job: suspend () -> String) {
        busy = true
        status = message
        scope.launch {
            status = runCatching { withContext(Dispatchers.IO) { job() } }.getOrElse { "That didn't work. Try again." }
            busy = false
        }
    }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null && password.length >= 8) work("Saving…") {
            val sealed = seal(password, collect(context))
            context.contentResolver.openOutputStream(uri)!!.use { it.write(sealed) }
            prefs(context, "backup").edit().putString("last", LocalDate.now().toString()).apply()
            "Saved. Keep the password somewhere safe: without it the file can't be opened."
        } else if (uri != null) status = "The password was lost on the way. Type it and save again."
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) work("Reading…") {
            val data = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            found = unseal(password, data)
            if (found == null) "Wrong password, or not a Ring File backup." else ""
        }
    }

    var weekly by remember { mutableStateOf(prefs(context, "backup").getString("uri", null) != null) }
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null && password.length >= 8) work("Saving…") {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            val locker = locker(password)
            write(context, uri, locker)
            val base = java.util.Base64.getEncoder()
            prefs(context, "backup").edit().putString("uri", uri.toString())
                .putString("salt", base.encodeToString(locker.salt)).putString("key", base.encodeToString(locker.key)).apply()
            weekly = true
            "Weekly backup is on, and the first one is saved."
        } else if (uri != null) status = "The password was lost on the way. Type it and try again."
    }

    Section("BACKUP")
    val last = prefs(context, "backup").getString("last", null)
    Label(if (last == null) "No backup yet. Your records exist only on this phone." else "Last backup: ${short(LocalDate.parse(last))}", 18, Soft)
    Field("Backup password, at least 8 characters", password, secret = true) { password = it }
    val ready = password.length >= 8 && !busy
    Pill("Save a backup", if (ready) Rust else Soft) {
        if (ready) create.launch("ringfile-${LocalDate.now()}.rfb") else status = "Type a password of at least 8 characters."
    }
    Pill("Restore a backup", Soft) {
        if (password.isNotEmpty() && !busy) pick.launch(arrayOf("*/*")) else status = "Type the backup's password first."
    }
    if (weekly) {
        val failed = prefs(context, "backup").getBoolean("failed", false)
        Label(
            if (failed) "The weekly backup could not be written. Turn it off and on again." else "Weekly backup is on. It runs when you open the app.",
            18, if (failed) Rust else Green,
        )
        TextLink("Turn weekly backup off", Soft) {
            prefs(context, "backup").edit().remove("uri").remove("salt").remove("key").remove("auto").remove("failed").apply()
            weekly = false
        }
    } else Pill("Back up every week", Soft) {
        if (ready) choose.launch("ringfile-weekly.rfb") else status = "Type a password of at least 8 characters first."
    }
    if (status.isNotEmpty()) Label(status, 18, Rust)
    found?.let { backup ->
        Label("Replace everything on this phone with this backup?", 20, bold = true)
        Pill("Yes, replace", Rust) {
            found = null
            work("Restoring…") {
                restore(context, backup)
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Restored.", Toast.LENGTH_LONG).show()
                    (context as? Activity)?.recreate()
                }
                "Restored."
            }
        }
        TextLink("No, keep what's here", Soft) { found = null }
    }
}
