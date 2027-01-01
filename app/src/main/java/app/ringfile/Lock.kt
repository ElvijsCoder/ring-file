package app.ringfile

import android.annotation.TargetApi
import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private fun prefs(c: Context) = c.getSharedPreferences("lock", Context.MODE_PRIVATE)

/** Fingerprint or the phone's own PIN. Asks on a fresh start and after a minute away. */
object Lock {
    private var unlocked = false
    private var leftAt = 0L

    fun isOn(c: Context) = prefs(c).getBoolean("on", false)

    /** False on old phones and when the phone has no screen lock, so you can never be shut out. */
    fun possible(c: Context) = Build.VERSION.SDK_INT >= 30 && canAsk(c)

    fun needed(c: Context): Boolean {
        if (leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > 60_000) unlocked = false
        leftAt = 0
        return isOn(c) && possible(c) && !unlocked
    }

    fun left() {
        leftAt = SystemClock.elapsedRealtime()
    }

    fun opened() {
        unlocked = true
        leftAt = 0
    }
}

private const val Ways = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

@TargetApi(30)
private fun canAsk(c: Context) =
    c.getSystemService(BiometricManager::class.java).canAuthenticate(Ways) == BiometricManager.BIOMETRIC_SUCCESS

@TargetApi(30)
private fun ask(c: Context, ok: () -> Unit) {
    BiometricPrompt.Builder(c).setTitle("Ring File").setAllowedAuthenticators(Ways).build().authenticate(
        CancellationSignal(), c.mainExecutor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = ok()
        },
    )
}

/** Keeps the app's picture out of the recent apps list while the lock is on. */
fun hideFromRecents(a: Activity) {
    if (Build.VERSION.SDK_INT >= 33) a.setRecentsScreenshotEnabled(!Lock.isOn(a))
}

@Composable
fun LockScreen(onOpen: () -> Unit) {
    val c = LocalContext.current
    fun tryIt() {
        if (Build.VERSION.SDK_INT >= 30) ask(c, onOpen)
    }
    LaunchedEffect(Unit) { tryIt() }
    BackHandler { (c as? Activity)?.moveTaskToBack(true) }
    Column(
        // swallows taps, so nothing underneath can be pressed
        Modifier.fillMaxSize().background(Paper)
            .clickable(remember { MutableInteractionSource() }, null) {}.padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Stamp("RING FILE", Rust)
        Label("Locked", 40)
        Pill("Unlock", Rust) { tryIt() }
    }
}

@Composable
fun LockSetting() {
    val c = LocalContext.current
    var on by remember { mutableStateOf(Lock.isOn(c)) }
    fun set(value: Boolean) {
        prefs(c).edit().putBoolean("on", value).apply()
        on = value
        (c as? Activity)?.let(::hideFromRecents)
    }
    if (!Lock.possible(c)) return
    Label(
        if (on) "Fingerprint lock is on." else "Lock the app with your fingerprint or phone PIN.",
        17, Soft, Modifier.padding(top = 10.dp),
    )
    TextLink(if (on) "Turn lock off" else "Turn lock on", Rust) {
        if (on) set(false)
        else if (Build.VERSION.SDK_INT >= 30) ask(c) {
            Lock.opened()
            set(true)
        }
    }
}
