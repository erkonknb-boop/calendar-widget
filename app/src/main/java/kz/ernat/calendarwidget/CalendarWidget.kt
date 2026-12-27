package kz.ernat.calendarwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import java.util.Calendar

class CalendarWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_calendar)
            views.setImageViewBitmap(R.id.calendar_image, drawCalendar())
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    private fun drawCalendar(): Bitmap {
        val w = 700
        val h = 640
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        bg.color = Color.parseColor("#1C1C1E")
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 60f, 60f, bg)

        val now = Calendar.getInstance()
        val today = now.get(Calendar.DAY_OF_MONTH)
        val month = now.get(Calendar.MONTH)
        val year = now.get(Calendar.YEAR)

        val months = arrayOf(
            "янв.", "фев.", "март", "апр.", "май", "июнь",
            "июль", "авг.", "сен.", "окт.", "ноя.", "дек."
        )

        val title = Paint(Paint.ANTI_ALIAS_FLAG)
        title.textAlign = Paint.Align.CENTER
        title.textSize = 44f
        title.isFakeBoldText = true
        title.color = Color.WHITE
        c.drawText(months[month], w / 2f - 70f, 70f, title)
        title.color = Color.parseColor("#FF3B30")
        c.drawText(year.toString(), w / 2f + 90f, 70f, title)

        val head = Paint(Paint.ANTI_ALIAS_FLAG)
        head.textAlign = Paint.Align.CENTER
        head.textSize = 32f
        head.color = Color.parseColor("#8E8E93")
        val days = arrayOf("П", "В", "С", "Ч", "П", "С", "В")
        val colW = w / 7f
        for (i in 0..6) {
            if (i == 6) head.color = Color.parseColor("#0A84FF")
            c.drawText(days[i], colW * i + colW / 2, 130f, head)
        }

        val first = Calendar.getInstance()
        first.set(year, month, 1)
        val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val total = first.getActualMaximum(Calendar.DAY_OF_MONTH)

        val num = Paint(Paint.ANTI_ALIAS_FLAG)
        num.textAlign = Paint.Align.CENTER
        num.textSize = 36f
        val circle = Paint(Paint.ANTI_ALIAS_FLAG)
        circle.color = Color.parseColor("#0A84FF")

        val rowH = 80f
        for (d in 1..total) {
            val idx = offset + d - 1
            val col = idx % 7
            val row = idx / 7
            val cx = colW * col + colW / 2
            val cy = 200f + rowH * row
            if (d == today) {
                c.drawRoundRect(
                    RectF(cx - 36f, cy - 42f, cx + 36f, cy + 24f),
                    18f, 18f, circle
                )
                num.color = Color.WHITE
                num.isFakeBoldText = true
            } else {
                num.color = if (col == 6) Color.parseColor("#0A84FF") else Color.WHITE
                num.isFakeBoldText = false
            }
            c.drawText(d.toString(), cx, cy, num)
        }
        return bmp
    }
}
