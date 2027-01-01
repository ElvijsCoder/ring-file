package app.ringfile

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.widget.RemoteViews
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = drawWidgets(context)
}

private class WidgetRow(val name: String, val area: String, val done: Boolean)

/** Today in the dotted-ring style: one arc per area round the day number, habits beside it. Tapping opens the app. */
fun drawWidgets(c: Context) {
    val manager = AppWidgetManager.getInstance(c)
    val ids = manager.getAppWidgetIds(ComponentName(c, TodayWidget::class.java))
    if (ids.isEmpty()) return
    val store = Store(c)
    val day = dayOf(LocalDateTime.now())
    val done = store.done(day)
    val areas = listOf("Body", "Spirit", "Mind").associateWith { store.area(it) }
    // ponytail: room for six; a fourth blood focus point would not show
    val rows = store.habits(day).take(6).map { id ->
        WidgetRow(store.name(id), areas.entries.firstOrNull { id in it.value }?.key ?: "Body", id in done)
    }
    val number = ChronoUnit.DAYS.between(store.first, day).toInt().coerceAtLeast(0) + 1
    val paused = store.awaySince != null

    val views = RemoteViews(c.packageName, R.layout.widget)
    views.setImageViewBitmap(R.id.art, art(number, rows, paused))
    val left = rows.count { !it.done }
    views.setContentDescription(
        R.id.art,
        "Day $number. " + if (paused) "Paused." else if (left == 0) "All done." else "Left: ${rows.filter { !it.done }.joinToString { it.name }}",
    )
    views.setOnClickPendingIntent(R.id.root, openApp(c, 20, "today"))
    manager.updateAppWidget(ids, views)
}

private const val White = 0xFFF2F2EE.toInt()
private const val Grey = 0xFF8A8A86.toInt()
private const val Dim = 0xFF2A2A2A.toInt()
private val Colours = mapOf("Body" to 0xFFD0835F.toInt(), "Spirit" to 0xFF8DB59F.toInt(), "Mind" to 0xFFC6AB5C.toInt())

// 5 by 7 dot digits
private val Digits = listOf(
    "01110 10001 10011 10101 11001 10001 01110", "00100 01100 00100 00100 00100 00100 01110",
    "01110 10001 00001 00010 00100 01000 11111", "11110 00001 00001 01110 00001 00001 11110",
    "00010 00110 01010 10010 11111 00010 00010", "11111 10000 11110 00001 00001 10001 01110",
    "00110 01000 10000 11110 10001 10001 01110", "11111 00001 00010 00100 01000 01000 01000",
    "01110 10001 10001 01110 10001 10001 01110", "01110 10001 10001 01111 00001 00010 01100",
).map { it.split(" ") }

private fun art(number: Int, rows: List<WidgetRow>, paused: Boolean): Bitmap {
    val scale = 3f
    val bitmap = Bitmap.createBitmap((340 * scale).toInt(), (160 * scale).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(scale, scale)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun dot(x: Float, y: Float, r: Float, colour: Int) {
        paint.style = Paint.Style.FILL
        paint.color = colour
        canvas.drawCircle(x, y, r, paint)
    }

    // three arcs of 17 dots, filled by how much of the area is done today
    listOf("Body" to 4f, "Spirit" to 124f, "Mind" to 244f).forEach { (area, from) ->
        val mine = rows.filter { it.area == area }
        val lit = if (paused || mine.isEmpty()) 0 else (17f * mine.count { it.done } / mine.size).roundToInt()
        for (i in 0 until 17) {
            val a = (from + i * 7f - 90f) * PI.toFloat() / 180f
            dot(80 + 60 * cos(a), 80 + 60 * sin(a), 2.8f, if (i < lit) Colours.getValue(area) else Dim)
        }
    }

    val text = number.toString()
    val gap = if (text.length > 2) 3.2f else 4.2f
    // each digit is 4 gaps wide with 2 between
    val x0 = 80 - (text.length * 6 - 2) * gap / 2
    text.forEachIndexed { i, digit ->
        Digits[digit - '0'].forEachIndexed { y, line ->
            line.forEachIndexed { x, on -> if (on == '1') dot(x0 + (i * 6 + x) * gap, 80 - 3 * gap + y * gap, gap * 0.38f, White) }
        }
    }

    paint.typeface = Typeface.MONOSPACE
    paint.textSize = 15f
    paint.letterSpacing = 0.12f
    fun write(s: String, x: Float, y: Float, colour: Int) {
        paint.style = Paint.Style.FILL
        paint.color = colour
        canvas.drawText(s, x, y, paint)
    }
    if (paused) write("PAUSED", 180f, 85f, Grey)
    else {
        val pitch = if (rows.size > 4) 22f else 27f
        rows.forEachIndexed { i, row ->
            val y = 80 + (i - (rows.size - 1) / 2f) * pitch
            val colour = Colours.getValue(row.area)
            if (row.done) dot(180f, y, 6f, colour)
            else {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.5f
                paint.color = colour
                canvas.drawCircle(180f, y, 6f, paint)
            }
            val name = if (row.name.length > 12) row.name.take(11) + "…" else row.name
            write(name.uppercase(), 198f, y + 5, if (row.done) Grey else White)
        }
    }
    return bitmap
}
