package kz.ernat.calendarwidget

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = TextView(this)
        text.text = "Виджет установлен.\nДолго нажми на главный экран, выбери Виджеты и найди Календарь."
        text.textSize = 18f
        text.setPadding(48, 96, 48, 48)
        setContentView(text)
    }
}
