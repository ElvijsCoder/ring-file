package app.ringfile

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime
import java.time.ZoneId

private class Reminder(val name: String, val about: String, val minute: Int)

private val Reminders = listOf(
    Reminder("Morning", "Intention and a sit, if not done yet", 7 * 60),
    Reminder("Workout", "Mon, Wed and Fri", 12 * 60),
    Reminder("Evening", "Debrief and anything still open", 21 * 60),
)

private fun prefs(c: Context) = c.getSharedPreferences("reminders", Context.MODE_PRIVATE)
private fun minuteOf(c: Context, i: Int) = prefs(c).getInt("t$i", Reminders[i].minute)
private fun isOn(c: Context, i: Int) = prefs(c).getBoolean("on$i", true)

private fun alarm(c: Context, i: Int) = PendingIntent.getBroadcast(
    c, i, Intent(c, ReminderReceiver::class.java).putExtra("which", i),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

/** Sets the next alarm for each reminder. Safe to call as often as you like. */
// ponytail: inexact alarms, so no extra permission; they can run some minutes late
fun scheduleReminders(c: Context) {
    val alarms = c.getSystemService(AlarmManager::class.java)
    Reminders.indices.forEach { i ->
        if (!isOn(c, i)) alarms.cancel(alarm(c, i))
        else {
            val next = nextAt(LocalDateTime.now(), minuteOf(c, i), workoutDaysOnly = i == 1)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), alarm(c, i))
        }
    }
}

fun openApp(c: Context, code: Int, screen: String) = PendingIntent.getActivity(
    c, code, Intent(c, MainActivity::class.java).putExtra("open", screen),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

private fun show(c: Context, i: Int) {
    val day = dayOf(LocalDateTime.now())
    val store = Store(c)
    if (store.awaySince != null) return
    val skipped = prefs(c).getString("skip", null) == day.toString()
    val open = store.habits(day).filter { it !in store.done(day) && !(it == "ex" && skipped) }
    val debriefed = store.entries("debriefs").any { it.date() == day }
    val left = open.joinToString { store.name(it) }
    val (title, text, screen) = when {
        i == 0 && "med" in open -> Triple("Morning", "An intention, then a quiet sit.", "spirit")
        i == 1 && "ex" in open -> Triple("Workout time", "About 40 minutes, or 10 on a bad day.", "session")
        i == 2 && !debriefed -> Triple(
            if (open.isEmpty()) "Close the day" else "${open.size} left today",
            if (open.isEmpty()) "A two-minute debrief." else "$left · then a two-minute debrief", "debrief",
        )
        i == 2 && open.isNotEmpty() -> Triple("${open.size} left today", left, "today")
        else -> return
    }
    val manager = c.getSystemService(NotificationManager::class.java)
    // a channel's sound is fixed once made, so a new sound needs a new channel id
    manager.deleteNotificationChannel("reminders")
    val channel = NotificationChannel("bowl", "Reminders", NotificationManager.IMPORTANCE_DEFAULT)
    // by name, because resource numbers can change between builds and the channel keeps this address
    channel.setSound(
        Uri.parse("android.resource://${c.packageName}/raw/chime"),
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build(),
    )
    manager.createNotificationChannel(channel)
    val note = Notification.Builder(c, "bowl")
        .setSmallIcon(R.drawable.ic_ring)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(openApp(c, i, screen))
        .setAutoCancel(true)
    if (i == 1) {
        note.addAction(Notification.Action.Builder(null, "10-min version", openApp(c, 10, "short")).build())
        val skip = PendingIntent.getBroadcast(
            c, 11, Intent(c, ReminderReceiver::class.java).putExtra("skip", true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        note.addAction(Notification.Action.Builder(null, "Not today", skip).build())
    }
    manager.notify(i, note.build())
}

/** Runs when an alarm is due, and after a restart or update, which clear all alarms. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val which = intent.getIntExtra("which", -1)
        if (which >= 0) show(context, which)
        // no more nudging about the workout today; the ring still shows what happened
        if (intent.getBooleanExtra("skip", false)) {
            prefs(context).edit().putString("skip", dayOf(LocalDateTime.now()).toString()).apply()
            context.getSystemService(NotificationManager::class.java).cancel(1)
        }
        scheduleReminders(context)
        drawWidgets(context)
    }
}

@Composable
fun RemindersScreen(active: Boolean, onBack: () -> Unit) {
    val c = LocalContext.current
    var changed by remember { mutableStateOf(0) }
    val allowed = remember(active, changed) { c.getSystemService(NotificationManager::class.java).areNotificationsEnabled() }
    fun openSettings() = c.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)
    )
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes ->
        changed++
        if (!yes) openSettings()
    }

    Column(
        Modifier.fillMaxSize().paper().safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
    ) {
        Stamp("‹ FILE", Rust, Modifier.clickable(onClick = onBack).padding(vertical = 12.dp))
        Label("Reminders", 44)
        Label("Tap a time to change it.", 18, Soft)
        Spacer(Modifier.height(12.dp))
        if (!allowed) {
            Pill("Allow notifications", Rust) {
                if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else openSettings()
            }
            Spacer(Modifier.height(12.dp))
        }
        // reading `changed` redraws the rows after an edit
        if (changed >= 0) Reminders.forEachIndexed { i, r ->
            val minute = minuteOf(c, i)
            val on = isOn(c, i)
            HorizontalDivider(color = Hair)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Label(r.name, 26, bold = true)
                    Label(r.about, 17, Soft)
                }
                Label(
                    "%02d:%02d".format(minute / 60, minute % 60), 28, if (on) Ink else Soft,
                    Modifier.clickable {
                        TimePickerDialog(c, { _, h, m ->
                            prefs(c).edit().putInt("t$i", h * 60 + m).apply()
                            scheduleReminders(c)
                            changed++
                        }, minute / 60, minute % 60, true).show()
                    }.padding(12.dp),
                )
                TextLink(if (on) "On" else "Off", if (on) Green else Soft) {
                    prefs(c).edit().putBoolean("on$i", !on).apply()
                    scheduleReminders(c)
                    changed++
                }
            }
        }
        HorizontalDivider(color = Hair)
        Spacer(Modifier.height(12.dp))
        Label("Water reminders stay with Shoreline.", 17, Soft, italic = true)
    }
}
