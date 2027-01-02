package app.ringfile

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.widget.RemoteViews
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = drawWidgets(context)
}

private class WidgetRow(val name: String, val area: String, val done: Boolean)

/** Today on paper: one growth ring per area round the day number, habits beside it. Tapping opens the app. */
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
    views.setImageViewBitmap(R.id.art, art(c, number, rows, paused))
    val left = rows.count { !it.done }
    views.setContentDescription(
        R.id.art,
        "Day $number. " + if (paused) "Paused." else if (left == 0) "All done." else "Left: ${rows.filter { !it.done }.joinToString { it.name }}",
    )
    views.setOnClickPendingIntent(R.id.root, openApp(c, 20, "today"))
    manager.updateAppWidget(ids, views)
}

private const val Bg = 0xFFF5F1E6.toInt()
private const val Text = 0xFF33352B.toInt()
private const val Faded = 0xFF5F5E50.toInt()
private const val Line = 0xFFCBC4AD.toInt()
private const val Red = 0xFF8A4C38.toInt()
private const val Wood = 0x7A6A45
private val Colours = mapOf("Body" to 0xA5624A, "Spirit" to 0x745F87, "Mind" to 0x94813D)

private fun solid(rgb: Int) = rgb or (0xFF shl 24)
private fun faint(rgb: Int, alpha: Int) = rgb or (alpha shl 24)

/** A slightly uneven arc, like a growth ring. Degrees run clockwise from the top. */
private fun wobble(cx: Float, cy: Float, r: Float, seed: Float, from: Float, sweep: Float): Path {
    val path = Path()
    val steps = (sweep / 3f).toInt().coerceAtLeast(1)
    for (i in 0..steps) {
        val a = (from + sweep * i / steps - 90f) * PI.toFloat() / 180f
        val rr = r + 1.1f * sin(3 * a + seed) + 0.7f * sin(5 * a + seed * 2)
        if (i == 0) path.moveTo(cx + rr * cos(a), cy + rr * sin(a)) else path.lineTo(cx + rr * cos(a), cy + rr * sin(a))
    }
    return path
}

private fun art(c: Context, number: Int, rows: List<WidgetRow>, paused: Boolean): Bitmap {
    val scale = 3f
    val bitmap = Bitmap.createBitmap((340 * scale).toInt(), (160 * scale).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(scale, scale)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val corners = Path()
    corners.addRoundRect(0f, 0f, 340f, 160f, 28f, 28f, Path.Direction.CW)
    canvas.clipPath(corners)

    fun stroke(path: Path, colour: Int, width: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = width
        paint.color = colour
        canvas.drawPath(path, paint)
    }
    fun write(s: String, x: Float, y: Float, font: Int, size: Float, colour: Int) {
        paint.style = Paint.Style.FILL
        paint.typeface = c.resources.getFont(font)
        paint.textSize = size
        paint.color = colour
        canvas.drawText(s, x, y, paint)
    }

    // wood in the bottom right corner
    for (i in 0 until 9) stroke(wobble(340f, 160f, 18f + i * 11f, i.toFloat(), 270f, 90f), faint(Wood, 40), 1f)
    // one thick ring per area, filled by how much of it is done today
    listOf("Body", "Spirit", "Mind").forEachIndexed { n, area ->
        val mine = rows.filter { it.area == area }
        val colour = Colours.getValue(area)
        val from = n * 120f + 5f
        stroke(wobble(80f, 80f, 62f, 2f, from, 110f), faint(colour, 46), 11f)
        val lit = if (paused || mine.isEmpty()) 0f else mine.count { it.done }.toFloat() / mine.size
        if (lit > 0f) stroke(wobble(80f, 80f, 62f, 2f, from, 110f * lit), solid(colour), 11f)
    }
    listOf(26f, 35f, 44f, 51f).forEachIndexed { i, r -> stroke(wobble(80f, 80f, r, i * 1.7f, 0f, 360f), faint(Wood, 77), 1f) }

    paint.textAlign = Paint.Align.CENTER
    write(number.toString(), 80f, 92f, R.font.cormorant_bold, if (number > 99) 30f else 38f, Text)
    paint.textAlign = Paint.Align.LEFT

    paint.letterSpacing = 0.2f
    write("TODAY", 168f, 34f, R.font.special_elite, 13f, Red)
    paint.letterSpacing = 0f
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 1f
    paint.color = Line
    canvas.drawLine(168f, 45f, 316f, 45f, paint)

    if (paused) write("Paused", 168f, 102f, R.font.cormorant_bold, 24f, Faded)
    else if (rows.isNotEmpty()) {
        val pitch = minOf(30f, 100f / rows.size)
        rows.forEachIndexed { i, row ->
            val y = 100 + (i - (rows.size - 1) / 2f) * pitch
            paint.style = if (row.done) Paint.Style.FILL else Paint.Style.STROKE
            paint.strokeWidth = 1.8f
            paint.color = solid(Colours.getValue(row.area))
            canvas.drawCircle(175f, y, minOf(6.5f, pitch * 0.35f), paint)
            val name = if (row.name.length > 14) row.name.take(13) + "…" else row.name
            write(name, 192f, y + 6, R.font.cormorant_bold, minOf(22f, pitch + 1), if (row.done) Faded else Text)
        }
    }
    return bitmap
}
