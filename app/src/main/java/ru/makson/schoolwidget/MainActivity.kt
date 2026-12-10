package ru.makson.schoolwidget

import android.app.Activity
import android.app.AlarmManager
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<Button>(R.id.editButton).setOnClickListener {
            startActivity(Intent(this, ScheduleEditorActivity::class.java))
        }

        findViewById<Button>(R.id.refreshButton).setOnClickListener {
            WidgetUpdater.updateAll(this)
            Toast.makeText(this, "Виджет обновлён", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.alarmButton).setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33) {
                val alarmManager = getSystemService(AlarmManager::class.java)
                if (!alarmManager.canScheduleExactAlarms()) {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                } else {
                    Toast.makeText(this, "Точные будильники уже разрешены", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "На этой версии Android разрешение не требуется", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        renderToday()
    }

    private fun renderToday() {
        val days = ScheduleStore.load(this)
        val now = System.currentTimeMillis()
        val today = ScheduleCalculator.timedLessons(days, LocalDate.now())

        findViewById<TextView>(R.id.todayLabel).text =
            "Сегодня · ${ScheduleCalculator.compute(days, now).dayLabel}"

        val container = findViewById<LinearLayout>(R.id.todayLessons)
        container.removeAllViews()

        if (today.isEmpty()) {
            container.addView(TextView(this).apply {
                text = "Уроков нет. откройте «Редактировать расписание», чтобы добавить их."
                textSize = 14f
                setTextColor(Color.GRAY)
                setPadding(dp(12), dp(12), dp(12), dp(12))
            })
            return
        }

        for (lesson in today) {
            val current = now >= lesson.startMs && now < lesson.endMs
            container.addView(TextView(this).apply {
                val room = if (lesson.lesson.room.isBlank()) "" else " · каб. ${lesson.lesson.room}"
                text = "${ScheduleCalculator.formatTime(lesson.startMs)} – " +
                    "${ScheduleCalculator.formatTime(lesson.endMs)}    ${lesson.lesson.name}$room"
                textSize = 15f
                setTextColor(if (current) Color.BLACK else Color.WHITE)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                if (current) {
                    background = GradientDrawable().apply {
                        setColor(Color.WHITE)
                        cornerRadius = dp(8).toFloat()
                    }
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
            })
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
