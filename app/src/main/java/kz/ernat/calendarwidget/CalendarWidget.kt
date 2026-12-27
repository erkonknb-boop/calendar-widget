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
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.widget.RemoteViews
import org.json.JSONObject
import java.net.URL
import java.util.Calendar
import kotlin.concurrent.thread

class CalendarWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_PREV = "kz.ernat.calendarwidget.PREV"
        const val ACTION_NEXT = "kz.ernat.calendarwidget.NEXT"
        const val PREFS = "calendar_prefs"
        const val KEY_OFFSET = "month_offset"
        const val KEY_WEATHER = "weather_json"
        const val KEY_WEATHER_TIME = "weather_time"
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) updateWidget(context, manager, id)
        loadWeather(context)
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
        updateAll(context)
    }

    private fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, CalendarWidget::class.java))
        for (id in ids) updateWidget(context, manager, id)
    }

    private fun loadWeather(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getLong(KEY_WEATHER_TIME, 0L)
        if (System.currentTimeMillis() - last < 20 * 60 * 1000L) return
        val result = goAsync()
        thread {
            try {
                val url = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=43.25&longitude=76.95" +
                    "&current=temperature_2m,weather_code" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                    "&timezone=auto&forecast_days=5"
                val conn = URL(url).openConnection()
                conn.connectTimeout = 4000
                conn.readTimeout = 4000
                val text = conn.getInputStream().bufferedReader().use { it.readText() }
                prefs.edit()
                    .putString(KEY_WEATHER, text)
                    .putLong(KEY_WEATHER_TIME, System.currentTimeMillis())
                    .apply()
                updateAll(context)
            } catch (e: Exception) {
            } finally {
                result?.finish()
            }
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
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val bmp = Bitmap.createBitmap(1400, 700, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        drawWeather(c, prefs.getString(KEY_WEATHER, null))
        c.save()
        c.translate(700f, 0f)
        drawCalendar(c, prefs.getInt(KEY_OFFSET, 0))
        c.restore()

        val views = RemoteViews(context.packageName, R.layout.widget_calendar)
        views.setImageViewBitmap(R.id.calendar_image, bmp)
        views.setOnClickPendingIntent(R.id.btn_prev, pending(context, ACTION_PREV, 1))
        views.setOnClickPendingIntent(R.id.btn_next, pending(context, ACTION_NEXT, 2))
        manager.updateAppWidget(id, views)
    }

    private fun paint(color: String, size: Float = 0f, bold: Boolean = false): Paint {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.parseColor(color)
        p.textSize = size
        p.typeface = Typeface.create(
            "sans-serif-medium", if (bold) Typeface.BOLD else Typeface.NORMAL
        )
        return p
    }

    private fun drawCloud(c: Canvas, cx: Float, cy: Float, s: Float) {
        val p = Path()
        p.addCircle(cx - s * 0.26f, cy + s * 0.10f, s * 0.24f, Path.Direction.CW)
        p.addCircle(cx + s * 0.02f, cy - s * 0.06f, s * 0.34f, Path.Direction.CW)
        p.addCircle(cx + s * 0.29f, cy + s * 0.10f, s * 0.24f, Path.Direction.CW)
        p.addRect(
            cx - s * 0.26f, cy + s * 0.08f, cx + s * 0.29f, cy + s * 0.34f,
            Path.Direction.CW
        )
        c.drawPath(p, paint("#FFFFFF"))
    }

    private fun drawSun(c: Canvas, cx: Float, cy: Float, r: Float) {
        val sun = paint("#FFD84A")
        c.drawCircle(cx, cy, r, sun)
        sun.strokeWidth = r * 0.3f
        sun.strokeCap = Paint.Cap.ROUND
        for (i in 0..7) {
            val a = Math.PI / 4 * i
            val dx = Math.cos(a).toFloat()
            val dy = Math.sin(a).toFloat()
            c.drawLine(
                cx + dx * r * 1.45f, cy + dy * r * 1.45f,
                cx + dx * r * 1.9f, cy + dy * r * 1.9f, sun
            )
        }
    }

    private fun drawIcon(c: Canvas, code: Int, cx: Float, cy: Float, s: Float) {
        if (code <= 1) {
            drawSun(c, cx, cy, s * 0.24f)
            return
        }
        if (code == 2) {
            drawSun(c, cx + s * 0.2f, cy - s * 0.2f, s * 0.19f)
            drawCloud(c, cx - s * 0.1f, cy + s * 0.08f, s * 0.9f)
            return
        }
        drawCloud(c, cx, cy, s)
        val snow = code in 71..77 || code == 85 || code == 86
        if (snow) {
            for (i in -1..1) {
                c.drawCircle(cx + i * s * 0.22f, cy + s * 0.5f, s * 0.06f, paint("#FFFFFF"))
            }
        } else if (code >= 51) {
            val rain = paint("#64B5FF")
            rain.strokeWidth = s * 0.08f
            rain.strokeCap = Paint.Cap.ROUND
            for (i in -1..1) {
                val x = cx + i * s * 0.22f
                c.drawLine(x, cy + s * 0.44f, x - s * 0.06f, cy + s * 0.58f, rain)
            }
        }
    }

    private fun drawWeather(c: Canvas, json: String?) {
        val bg = paint("#252C3A")
        bg.shader = LinearGradient(
            0f, 0f, 0f, 700f,
            Color.parseColor("#2F3847"), Color.parseColor("#1E2230"),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(RectF(10f, 0f, 690f, 700f), 90f, 90f, bg)

        var now = "--"
        var nowCode = 3
        var hi = "--"
        var lo = "--"
        val names = ArrayList<String>()
        val codes = ArrayList<Int>()
        val mins = ArrayList<Int>()
        val maxs = ArrayList<Int>()
        val week = arrayOf("Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб")

        if (json != null) {
            try {
                val o = JSONObject(json)
                val cur = o.getJSONObject("current")
                now = Math.round(cur.getDouble("temperature_2m")).toString()
                nowCode = cur.getInt("weather_code")
                val d = o.getJSONObject("daily")
                val time = d.getJSONArray("time")
                val tmax = d.getJSONArray("temperature_2m_max")
                val tmin = d.getJSONArray("temperature_2m_min")
                val wc = d.getJSONArray("weather_code")
                hi = Math.round(tmax.getDouble(0)).toString()
                lo = Math.round(tmin.getDouble(0)).toString()
                for (i in 1..4) {
                    val part = time.getString(i).split("-")
                    val cal = Calendar.getInstance()
                    cal.set(part[0].toInt(), part[1].toInt() - 1, part[2].toInt())
                    names.add(week[cal.get(Calendar.DAY_OF_WEEK) - 1])
                    codes.add(wc.getInt(i))
                    mins.add(Math.round(tmin.getDouble(i)).toInt())
                    maxs.add(Math.round(tmax.getDouble(i)).toInt())
                }
            } catch (e: Exception) {
            }
        }

        val city = paint("#FFFFFF", 62f, true)
        c.drawText("Алматы", 70f, 105f, city)

        val ax = 70f + city.measureText("Алматы") + 16f
        val arrow = Path()
        arrow.moveTo(ax + 40f, 56f)
        arrow.lineTo(ax + 22f, 100f)
        arrow.lineTo(ax + 18f, 78f)
        arrow.lineTo(ax - 4f, 74f)
        arrow.close()
        c.drawPath(arrow, paint("#FFFFFF"))

        c.drawText("$now°", 70f, 225f, paint("#FFFFFF", 132f))
        drawIcon(c, nowCode, 605f, 90f, 72f)

        val top = paint("#FFFFFF", 52f, true)
        top.textAlign = Paint.Align.RIGHT
        c.drawText("↑  $hi°", 640f, 175f, top)
        val bottom = paint("#A3ABBB", 52f, true)
        bottom.textAlign = Paint.Align.RIGHT
        c.drawText("↓ $lo°", 640f, 242f, bottom)

        for (i in names.indices) {
            val y = 335f + i * 97f
            c.drawText(names[i], 70f, y, paint("#FFFFFF", 52f, true))
            drawIcon(c, codes[i], 255f, y - 20f, 68f)
            val min = paint("#A3ABBB", 52f, true)
            min.textAlign = Paint.Align.RIGHT
            c.drawText(mins[i].toString(), 505f, y, min)
            val max = paint("#FFFFFF", 52f, true)
            max.textAlign = Paint.Align.RIGHT
            c.drawText("${maxs[i]}°", 640f, y, max)
        }
    }

    private fun drawCalendar(c: Canvas, offset: Int) {
        c.drawRoundRect(RectF(10f, 0f, 690f, 700f), 90f, 90f, paint("#161618"))

        val today = Calendar.getInstance()
        val shown = Calendar.getInstance()
        shown.set(Calendar.DAY_OF_MONTH, 1)
        shown.add(Calendar.MONTH, offset)
        val year = shown.get(Calendar.YEAR)
        val month = shown.get(Calendar.MONTH)

        val months = arrayOf(
            "янв.", "февр.", "март", "апр.", "май", "июнь",
            "июль", "авг.", "сент.", "окт.", "нояб.", "дек."
        )
        val title = paint("#FFFFFF", 50f, true)
        val mText = months[month]
        val yText = " $year"
        var x = (700f - title.measureText(mText + yText)) / 2f
        c.drawText(mText, x, 90f, title)
        x += title.measureText(mText)
        title.color = Color.parseColor("#FF453A")
        c.drawText(yText, x, 90f, title)

        // стрелки на одном уровне с названием месяца
        val arrow = paint("#FFFFFF")
        arrow.strokeWidth = 9f
        arrow.strokeCap = Paint.Cap.ROUND
        val ay = 73f
        c.drawLine(92f, ay - 19f, 72f, ay, arrow)
        c.drawLine(72f, ay, 92f, ay + 19f, arrow)
        c.drawLine(608f, ay - 19f, 628f, ay, arrow)
        c.drawLine(628f, ay, 608f, ay + 19f, arrow)

        val left = 50f
        val colW = 600f / 7f
        val todayColumn = (today.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val days = arrayOf("П", "В", "С", "Ч", "П", "С", "В")
        for (i in 0..6) {
            val head = paint(if (i == todayColumn) "#4C8DF6" else "#8E8E93", 34f)
            head.textAlign = Paint.Align.CENTER
            c.drawText(days[i], left + colW * i + colW / 2, 155f, head)
        }
        c.drawRect(left, 178f, 650f, 180f, paint("#3A3A3C"))

        val cell = Calendar.getInstance()
        cell.set(year, month, 1, 12, 0, 0)
        val before = (cell.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val weeks = (before + cell.getActualMaximum(Calendar.DAY_OF_MONTH) + 6) / 7
        cell.add(Calendar.DAY_OF_MONTH, -before)

        val gridTop = 188f
        val rowH = 480f / weeks
        val half = minOf(rowH / 2f - 3f, 40f)

        for (row in 0 until weeks) {
            val top = gridTop + rowH * row
            val mid = top + rowH / 2f

            val check = cell.clone() as Calendar
            for (col in 0..6) {
                if (sameDay(check, today)) {
                    c.drawRect(left, mid - half, 650f, mid + half, paint("#2C2C2E"))
                }
                check.add(Calendar.DAY_OF_MONTH, 1)
            }

            for (col in 0..6) {
                val cx = left + colW * col + colW / 2
                val isToday = sameDay(cell, today)
                if (isToday) {
                    c.drawRoundRect(
                        RectF(cx - 38f, mid - half, cx + 38f, mid + half),
                        18f, 18f, paint("#4C8DF6")
                    )
                }
                val inMonth = cell.get(Calendar.MONTH) == month
                val num = paint(
                    if (inMonth || isToday) "#FFFFFF" else "#8E8E93", 40f, isToday
                )
                num.textAlign = Paint.Align.CENTER
                c.drawText(cell.get(Calendar.DAY_OF_MONTH).toString(), cx, mid + 14f, num)
                cell.add(Calendar.DAY_OF_MONTH, 1)
            }
        }
    }

    private fun sameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }
}
