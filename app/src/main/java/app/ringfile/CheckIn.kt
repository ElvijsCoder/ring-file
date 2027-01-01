package app.ringfile

import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import java.time.LocalDate

/** Asks for weight or tape when they are due, at most once a day. */
@Composable
fun CheckIn(store: Store, today: LocalDate, open: (String) -> Unit) {
    if (store.asked == today.toString() || store.awaySince != null) return
    val weight = weightDue(store.entries("weight").maxOfOrNull { it.date() }, today)
    val tape = tapeDue(store.entries("tape").maxOfOrNull { it.date() }, today)
    if (!weight && !tape) return
    val what = listOfNotNull("your weight".takeIf { weight }, "the tape measurements".takeIf { tape }).joinToString(" and ")
    val later = { store.asked = today.toString() }
    AlertDialog(
        onDismissRequest = later,
        containerColor = Paper,
        title = { Label("Check-in", 28, bold = true) },
        text = { Label("Time for $what.", 20) },
        confirmButton = {
            TextLink("Log it", Rust) {
                later()
                open("measure")
            }
        },
        dismissButton = { TextLink("Later", Soft, later) },
    )
}
