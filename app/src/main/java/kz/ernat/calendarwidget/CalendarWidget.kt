package kz.ernat.calendarwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import java.util.Calendar

class CalendarWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_PREV = "kz.ernat.calendarwidget.PREV"
        const val ACTION_NEXT = "kz.ernat.calendarwidget.NEXT"
        const val PREFS = "calendar_prefs"
        const val KEY_OFFSET = "month_offset"
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var offset = prefs.getInt(KEY_OFFSET, 0)
        when (intent.action) {
            ACTION_PREV -> offset -= 1
            ACTION_NEXT -> offset += 1
            else -> return
        }
        prefs.edit().putInt(KEY_OFFSET, offset).apply()
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, CalendarWidget::class.java))
        for (id in ids) {
            updateWidget(context, manager, id)
        }
    }

    private fun pending(context: Context, action: String, code: Int): PendingIntent {
        val intent = Intent(context, CalendarWidget::class.java)
        intent.action = action
        return PendingIntent.getBroadcast(
            context, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
        val offset = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_OFFSET, 0)
        val views = RemoteViews(context.packageName, R.layout.widget_calendar)
        views.setImageViewBitmap(R.id.calendar_image, drawCalendar(offset))
        views.setOnClickPendingIntent(R.id.btn_prev, pending(context, ACTION_PREV, 1))
        views.setOnClickPendingIntent(R.id.btn_next, pending(context, ACTION_NEXT, 2))
        manager.updateAppWidget(id, views)
    }

    private fun drawCalendar(offset: Int): Bitmap {
        val w = 700
        val h = 700
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        bg.color = Color.parseColor("#1C1C1E")
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 70f, 70f, bg)

        val now = Calendar.getInstance()
        val todayY = now.get(Calendar.YEAR)
        val todayM = now.get(Calendar.MONTH)
        val todayD = now.get(Calendar.DAY_OF_MONTH)

        val shown = Calendar.getInstance()
        shown.set(Calendar.DAY_OF_MONTH, 1)
        shown.add(Calendar.MONTH, offset)
        val year = shown.get(Calendar.YEAR)
        val month = shown.get(Calendar.MONTH)

        val months = arrayOf(
            "янв.", "фев.", "март", "апр.", "май", "июнь",
            "июль", "авг.", "сен.", "окт.", "ноя.", "дек."
        )

        val title = Paint(Paint.ANTI_ALIAS_FLAG)
        title.textSize = 46f
        title.isFakeBoldText = true
        val mText = months[month]
        val yText = " " + year.toString()
        val total = title.measureText(mText) + title.measureText(yText)
        var x = (w - total) / 2f
        title.color = Color.WHITE
        c.drawText(mText, x, 80f, title)
        x += title.measureText(mText)
        title.color = Color.parseColor("#FF3B30")
        c.drawText(yText, x, 80f, title)

        val arrow = Paint(Paint.ANTI_ALIAS_FLAG)
        arrow.color = Color.WHITE
        arrow.style = Paint.Style.STROKE
        arrow.strokeWidth = 8f
        arrow.strokeCap = Paint.Cap.ROUND
        c.drawLine(75f, 62f, 55f, 42f, arrow)
        c.drawLine(55f, 42f, 75f, 22f, arrow)
        c.drawLine(w - 75f, 62f, w - 55f, 42f, arrow)
        c.drawLine(w - 55f, 42f, w - 75f, 22f, arrow)

        val head = Paint(Paint.ANTI_ALIAS_FLAG)
        head.textAlign = Paint.Align.CENTER
        head.textSize = 30f
        val days = arrayOf("П", "В", "С", "Ч", "П", "С", "В")
        val colW = w / 7f
        for (i in 0..6) {
            head.color = if (i == 6) Color.parseColor("#0A84FF") else Color.parseColor("#8E8E93")
            c.drawText(days[i], colW * i + colW / 2, 150f, head)
        }

        val first = Calendar.getInstance()
        first.set(year, month, 1, 0, 0, 0)
        val offsetDays = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val start = first.clone() as Calendar
        start.add(Calendar.DAY_OF_MONTH, -offsetDays)

        val num = Paint(Paint.ANTI_ALIAS_FLAG)
        num.textAlign = Paint.Align.CENTER
        num.textSize = 36f
        val blue = Paint(Paint.ANTI_ALIAS_FLAG)
        blue.color = Color.parseColor("#0A84FF")
        val weekBar = Paint(Paint.ANTI_ALIAS_FLAG)
        weekBar.color = Color.parseColor("#33FFFFFF")

        val rowH = 88f
        val gridTop = 190f
        val cell = start.clone() as Calendar
        for (row in 0..5) {
            val rowStart = cell.clone() as Calendar
            var isThisWeek = false
            for (col in 0..6) {
                val t = rowStart.clone() as Calendar
                t.add(Calendar.DAY_OF_MONTH, col)
                if (t.get(Calendar.YEAR) == todayY &&
                    t.get(Calendar.MONTH) == todayM &&
                    t.get(Calendar.DAY_OF_MONTH) == todayD
                ) isThisWeek = true
            }
            val top = gridTop + rowH * row
            if (isThisWeek) {
                c.drawRoundRect(
                    RectF(20f, top, w - 20f, top + rowH - 8f),
                    24f, 24f, weekBar
                )
            }
            for (col in 0..6) {
                val d = cell.get(Calendar.DAY_OF_MONTH)
                val m = cell.get(Calendar.MONTH)
                val y = cell.get(Calendar.YEAR)
                val cx = colW * col + colW / 2
                val cy = top + 52f
                val isToday = (y == todayY && m == todayM && d == todayD)
                val inMonth = (m == month)
                if (isToday) {
                    c.drawRoundRect(
                        RectF(cx - 36f, top + 2f, cx + 36f, top + rowH - 10f),
                        20f, 20f, blue
                    )
                    num.color = Color.WHITE
                    num.isFakeBoldText = true
                } else {
                    num.isFakeBoldText = false
                    num.color = when {
                        !inMonth -> Color.parseColor("#636366")
                        col == 6 -> Color.parseColor("#0A84FF")
                        else -> Color.WHITE
                    }
                }
                c.drawText(d.toString(), cx, cy, num)
                cell.add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        return bmp
    }
}
