package app.ringfile

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = drawWidgets(context)
}

/** Today's habits and whether each is done. Tapping opens the app. */
fun drawWidgets(c: Context) {
    val manager = AppWidgetManager.getInstance(c)
    val ids = manager.getAppWidgetIds(ComponentName(c, TodayWidget::class.java))
    if (ids.isEmpty()) return
    val store = Store(c)
    val day = dayOf(LocalDateTime.now())
    val habits = store.habits(day)
    val done = store.done(day)
    val left = habits.count { it !in done }
    val views = RemoteViews(c.packageName, R.layout.widget)
    val number = ChronoUnit.DAYS.between(store.first, day).toInt().coerceAtLeast(0) + 1
    views.setTextViewText(R.id.title, "Day $number · ${if (store.awaySince != null) "paused" else if (left == 0) "on the tree" else "$left left"}")
    // ponytail: room for six; a fourth blood focus point would not show
    intArrayOf(R.id.h0, R.id.h1, R.id.h2, R.id.h3, R.id.h4, R.id.h5).forEachIndexed { i, slot ->
        val id = habits.getOrNull(i)
        views.setViewVisibility(slot, if (id == null) View.INVISIBLE else View.VISIBLE)
        if (id != null) views.setTextViewText(slot, "${if (id in done) "●" else "○"}  ${store.name(id)}")
    }
    views.setOnClickPendingIntent(R.id.root, openApp(c, 20, "today"))
    manager.updateAppWidget(ids, views)
}
