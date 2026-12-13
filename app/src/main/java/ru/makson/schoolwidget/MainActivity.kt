package ru.makson.schoolwidget

import android.app.Activity
import android.app.AlarmManager
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate

class MainActivity : Activity() {

    private val themeChips = mutableListOf<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<TextView>(R.id.editButton).setOnClickListener {
            try {
                startActivity(Intent(this, ScheduleEditorActivity::class.java))
            } catch (e: Exception) {
                // Редактор откроется в следующий раз, приложение остаётся рабочим.
            }
        }

        findViewById<TextView>(R.id.refreshButton).setOnClickListener {
            try {
                WidgetUpdater.updateAll(this)
            } catch (e: Exception) {
                // Обновление виджета не должно ронять экран.
            }
            findViewById<TextView>(R.id.hintText).setText(R.string.refresh_done)
        }

        try { setupThemeChips() } catch (e: Exception) { /* темы не критичны для запуска */ }
        try { setupAlarmButton() } catch (e: Exception) { /* кнопка не критична */ }
    }

    override fun onResume() {
        super.onResume()
        try { renderToday() } catch (e: Exception) { /* покажем пустой список */ }
        try {
            renderPreview()
        } catch (e: Exception) {
            showPreviewFallback(e)
        }
        try { updateAlarmButton() } catch (e: Exception) { /* не критично */ }
    }

    private fun setupThemeChips() {
        val row = findViewById<LinearLayout>(R.id.themeRow)
        val current = ThemeStore.load(this)
        WidgetTheme.entries.forEach { theme ->
            val chip = TextView(this).apply {
                text = getString(theme.labelRes)
                textSize = 12f
                setTextColor(if (theme == current) 0xFF0B1020.toInt() else getColor(R.color.text_primary))
                gravity = android.view.Gravity.CENTER
                minHeight = dp(40)
                isSingleLine = true
                setPadding(dp(14), dp(8), dp(14), dp(8))
                background = chipBackground(theme, theme == current)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(8) }
                setOnClickListener {
                    ThemeStore.save(this@MainActivity, theme)
                    themeChips.forEach { other ->
                        val selected = other.tag as WidgetTheme
                        other.setTextColor(
                            if (selected == theme) 0xFF0B1020.toInt() else getColor(R.color.text_primary)
                        )
                        other.background = chipBackground(selected, selected == theme)
                    }
                    WidgetUpdater.updateAll(this@MainActivity, reschedule = false)
                    renderPreview()
                }
            }
            chip.tag = theme
            themeChips.add(chip)
            row.addView(chip)
        }
    }

    private fun chipBackground(theme: WidgetTheme, selected: Boolean): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(if (selected) theme.swatchColor else getColor(R.color.surface_raised))
            setStroke(dp(1), if (selected) theme.swatchColor else getColor(R.color.outline))
        }

    private fun setupAlarmButton() {
        findViewById<TextView>(R.id.alarmButton).setOnClickListener {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            } else {
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            }
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
            } else {
                Toast.makeText(this, R.string.alarms_old, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateAlarmButton() {
        val button = findViewById<TextView>(R.id.alarmButton)
        val needed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        button.visibility = if (needed) android.view.View.VISIBLE else android.view.View.GONE
    }

    private fun renderToday() {
        val days = ScheduleStore.load(this)
        val now = System.currentTimeMillis()
        val today = ScheduleCalculator.timedLessons(days, LocalDate.now())

        val label = ScheduleCalculator.compute(days, now).dayLabel
        findViewById<TextView>(R.id.todayLabel).text =
            "$label · ${getString(R.string.lessons_count, today.size)}"

        val container = findViewById<LinearLayout>(R.id.todayLessons)
        container.removeAllViews()

        if (today.isEmpty()) {
            container.addView(TextView(this).apply {
                text = getString(R.string.hint_empty_main)
                textSize = 13f
                setTextColor(getColor(R.color.text_secondary))
                setPadding(dp(4), dp(8), dp(4), dp(8))
            })
            return
        }

        for (lesson in today) {
            val row = layoutInflater.inflate(R.layout.main_lesson_row, container, false) as LinearLayout
            val current = now >= lesson.startMs && now < lesson.endMs
            row.isSelected = current
            row.findViewById<TextView>(R.id.main_row_time).text =
                "${ScheduleCalculator.formatTime(lesson.startMs)} – ${ScheduleCalculator.formatTime(lesson.endMs)}"
            row.findViewById<TextView>(R.id.main_row_name).text =
                ScheduleCalculator.fullLabel(lesson.lesson).substringBefore(" · каб.")
            row.findViewById<TextView>(R.id.main_row_room).text =
                if (lesson.lesson.room.isBlank()) "" else "каб. ${lesson.lesson.room}"
            container.addView(row)
        }
    }

    private fun renderPreview() {
        WidgetUpdater.renderPreview(this, findViewById(R.id.widgetPreview))
    }

    private fun showPreviewFallback(error: Exception) {
        runCatching {
            val detail = error.message ?: error.javaClass.simpleName
            findViewById<LinearLayout>(R.id.widgetPreview).apply {
                removeAllViews()
                addView(TextView(this@MainActivity).apply {
                    text = "Предпросмотр недоступен: $detail\nВиджет на главном экране работает обычным образом."
                    textSize = 12f
                    setTextColor(getColor(R.color.text_secondary))
                    gravity = android.view.Gravity.CENTER
                })
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
