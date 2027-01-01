package app.ringfile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Asks to read steps, water and sleep. */
@Composable
fun HealthSection(store: Store, today: LocalDate) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf(healthAllowed(context)) }
    var status by remember { mutableStateOf("") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        allowed = healthAllowed(context)
        status = if (allowed) "Connected." else "Not allowed. You can allow it in Health Connect, under App permissions."
        scope.launch { syncHealth(context.applicationContext, store, today) }
    }

    Section("HEALTH CONNECT")
    when {
        !healthThere() -> Label("Needs Android 14 or newer.", 18, Soft)
        allowed -> {
            Label("Connected. Ring File only reads steps, water and sleep, when it is open.", 18, Soft)
            TextLink("Read again now", Green) {
                status = "Reading…"
                scope.launch {
                    syncHealth(context.applicationContext, store, today)
                    status = "Up to date."
                }
            }
        }
        else -> {
            Label("Let Ring File read your steps, water and sleep. Nothing is written or sent.", 18, Soft)
            Pill("Connect", Green) { ask.launch(HealthPermissions) }
        }
    }
    if (status.isNotEmpty()) Label(status, 17, Soft)
}
