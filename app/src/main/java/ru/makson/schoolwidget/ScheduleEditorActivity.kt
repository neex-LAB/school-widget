package ru.makson.schoolwidget

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class ScheduleEditorActivity : Activity() {

    private data class RowViews(
        val root: View,
        val name: EditText,
        val start: EditText,
        val end: EditText
    )

    private companion object {
        val DAY_NAMES = arrayOf(
            "Понедельник", "Вторник", "Среда", "Четверг",
            "Пятница", "Суббота", "Воскресенье"
        )
        val TIME_REGEX = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
    }

    private lateinit var days: MutableList<DaySchedule>
    private lateinit var rowsContainer: LinearLayout
    private lateinit var spinner: Spinner
    private var currentDay = 1
    private val rows = mutableListOf<RowViews>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor)

        days = ScheduleStore.load(this).toMutableList()
        for (day in 1..7) {
            if (days.none { it.day == day }) days.add(DaySchedule(day, emptyList()))
        }
        days.sortBy { it.day }

        rowsContainer = findViewById(R.id.lessonRows)
        spinner = findViewById(R.id.daySpinner)
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, DAY_NAMES)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                collectCurrentDay()
                currentDay = position + 1
                renderDay()
            }

            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }

        findViewById<Button>(R.id.addButton).setOnClickListener {
            collectCurrentDay()
            val index = days.indexOfFirst { it.day == currentDay }
            val existing = if (index >= 0) days[index].lessons else emptyList()
            val updated = DaySchedule(currentDay, existing + Lesson("", "08:30", "09:15"))
            if (index >= 0) days[index] = updated else days.add(updated)
            renderDay()
        }

        findViewById<Button>(R.id.saveButton).setOnClickListener { save() }
        renderDay()
    }

    private fun collectCurrentDay() {
        val lessons = rows.map { row ->
            Lesson(
                row.name.text.toString().trim(),
                row.start.text.toString().trim(),
                row.end.text.toString().trim()
            )
        }
        val index = days.indexOfFirst { it.day == currentDay }
        val updated = DaySchedule(currentDay, lessons)
        if (index >= 0) days[index] = updated else days.add(updated)
    }

    private fun renderDay() {
        rowsContainer.removeAllViews()
        rows.clear()

        val lessons = days.firstOrNull { it.day == currentDay }?.lessons.orEmpty()
        if (lessons.isEmpty()) {
            rowsContainer.addView(TextView(this).apply {
                text = "Нет уроков — нажмите «Добавить урок»."
                textSize = 14f
                setTextColor(Color.GRAY)
                setPadding(dp(4), dp(12), dp(4), dp(12))
            })
            return
        }
        for (lesson in lessons) addRow(lesson)
    }

    private fun addRow(lesson: Lesson) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }

        val name = EditText(this).apply {
            hint = getString(R.string.lesson_hint)
            setText(lesson.name)
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(dp(6), dp(8), dp(6), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 3f)
        }

        val start = timeField(lesson.start, 1.2f)
        val end = timeField(lesson.end, 1.2f)

        val delete = TextView(this).apply {
            text = "×"
            textSize = 24f
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(4), dp(6), dp(4))
        }

        val row = RowViews(root, name, start, end)
        delete.setOnClickListener {
            rowsContainer.removeView(root)
            rows.remove(row)
        }

        root.addView(name)
        root.addView(start)
        root.addView(end)
        root.addView(delete)
        rowsContainer.addView(root)
        rows.add(row)
    }

    private fun timeField(value: String, weight: Float): EditText = EditText(this).apply {
        hint = getString(R.string.time_hint)
        setText(value)
        isSingleLine = true
        inputType = InputType.TYPE_CLASS_TEXT
        setTextColor(Color.WHITE)
        setHintTextColor(Color.GRAY)
        setBackgroundColor(Color.TRANSPARENT)
        setPadding(dp(4), dp(8), dp(4), dp(8))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight)
    }

    private fun save() {
        collectCurrentDay()
        for (day in days) {
            for (lesson in day.lessons) {
                if (!lesson.start.matches(TIME_REGEX) || !lesson.end.matches(TIME_REGEX)) {
                    Toast.makeText(
                        this,
                        "Проверьте время: ${lesson.start} – ${lesson.end} (формат 08:30)",
                        Toast.LENGTH_LONG
                    ).show()
                    return
                }
            }
        }
        ScheduleStore.save(this, days)
        WidgetUpdater.updateAll(this)
        Toast.makeText(this, "Сохранено, виджет обновлён", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
