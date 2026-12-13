package ru.makson.schoolwidget

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate

class ScheduleEditorActivity : Activity() {

    private data class RowViews(
        val root: View,
        val name: EditText,
        val start: EditText,
        val end: EditText,
        val room: EditText
    )

    private data class ValidationError(val day: Int, val message: String)

    private companion object {
        val DAY_SHORT = arrayOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС")
        val DAY_NAMES = arrayOf(
            "Понедельник", "Вторник", "Среда", "Четверг",
            "Пятница", "Суббота", "Воскресенье"
        )
        val TIME_REGEX = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
    }

    private lateinit var days: MutableList<DaySchedule>
    private var currentDay = LocalDate.now().dayOfWeek.value
    private val rows = mutableListOf<RowViews>()
    private val chips = mutableListOf<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor)

        days = ScheduleStore.load(this).toMutableList()
        for (day in 1..7) {
            if (days.none { it.day == day }) days.add(DaySchedule(day, emptyList()))
        }
        days.sortBy { it.day }

        buildChips()

        findViewById<View>(R.id.addButton).setOnClickListener {
            collectCurrentDay()
            val index = days.indexOfFirst { it.day == currentDay }
            val existing = if (index >= 0) days[index].lessons else emptyList()
            val updated = DaySchedule(currentDay, existing + Lesson("", "08:30", "09:15", ""))
            if (index >= 0) days[index] = updated else days.add(updated)
            renderDay()
        }

        findViewById<View>(R.id.saveButton).setOnClickListener { save() }
        renderDay()
    }

    private fun buildChips() {
        val container = findViewById<LinearLayout>(R.id.dayChips)
        for (day in 1..7) {
            val chip = TextView(this).apply {
                text = DAY_SHORT[day - 1]
                textSize = 13f
                gravity = android.view.Gravity.CENTER
                minWidth = dp(52)
                minHeight = dp(42)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener {
                    collectCurrentDay()
                    currentDay = day
                    renderDay()
                }
            }
            chip.tag = day
            chips.add(chip)
            container.addView(chip)
        }
    }

    private fun renderChips() {
        chips.forEach { chip ->
            val day = chip.tag as Int
            val selected = day == currentDay
            chip.setTextColor(if (selected) 0xFF0B1020.toInt() else getColor(R.color.text_primary))
            chip.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(if (selected) getColor(R.color.accent) else getColor(R.color.surface_raised))
                setStroke(dp(1), if (selected) getColor(R.color.accent) else getColor(R.color.outline))
            }
        }
    }

    private fun collectCurrentDay() {
        val lessons = rows.map { row ->
            Lesson(
                row.name.text.toString().trim(),
                row.start.text.toString().trim(),
                row.end.text.toString().trim(),
                row.room.text.toString().trim()
            )
        }
        val index = days.indexOfFirst { it.day == currentDay }
        val updated = DaySchedule(currentDay, lessons)
        if (index >= 0) days[index] = updated else days.add(updated)
    }

    private fun renderDay() {
        val container = findViewById<LinearLayout>(R.id.lessonRows)
        container.removeAllViews()
        rows.clear()

        val lessons = days.firstOrNull { it.day == currentDay }?.lessons.orEmpty()
        findViewById<TextView>(R.id.emptyHint).visibility =
            if (lessons.isEmpty()) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.lessonCount).text =
            getString(R.string.lessons_count, lessons.size)
        findViewById<TextView>(R.id.validationHint).visibility = View.GONE
        renderChips()

        for ((index, lesson) in lessons.withIndex()) addRow(index, lesson)
    }

    private fun addRow(index: Int, lesson: Lesson) {
        val root = layoutInflater.inflate(
            R.layout.editor_lesson_row,
            findViewById(R.id.lessonRows),
            false
        ) as LinearLayout
        root.findViewById<TextView>(R.id.row_number).text = (index + 1).toString()

        val name = root.findViewById<EditText>(R.id.row_name)
        val start = root.findViewById<EditText>(R.id.row_start)
        val end = root.findViewById<EditText>(R.id.row_end)
        val room = root.findViewById<EditText>(R.id.row_room)
        name.setText(lesson.name)
        start.setText(lesson.start)
        end.setText(lesson.end)
        room.setText(lesson.room)

        val row = RowViews(root, name, start, end, room)
        root.findViewById<View>(R.id.row_delete).setOnClickListener {
            findViewById<LinearLayout>(R.id.lessonRows).removeView(root)
            rows.remove(row)
            collectCurrentDay()
            renderDay()
        }

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                row.name.setBackgroundResource(R.drawable.field_bg)
                row.start.setBackgroundResource(R.drawable.field_bg)
                row.end.setBackgroundResource(R.drawable.field_bg)
            }
        }
        name.addTextChangedListener(watcher)
        start.addTextChangedListener(watcher)
        end.addTextChangedListener(watcher)

        findViewById<LinearLayout>(R.id.lessonRows).addView(root)
        rows.add(row)
    }

    private fun save() {
        val saveButton = findViewById<View>(R.id.saveButton)
        saveButton.isEnabled = false
        collectCurrentDay()
        val error = validate()
        if (error != null) {
            currentDay = error.day
            renderDay()
            findViewById<TextView>(R.id.validationHint).apply {
                text = error.message
                visibility = View.VISIBLE
            }
            markInvalidRows()
            saveButton.isEnabled = true
            return
        }
        ScheduleStore.save(this, days)
        WidgetUpdater.updateAll(this)
        Toast.makeText(this, R.string.saved_done, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun validate(): ValidationError? {
        for (day in days) {
            for ((index, lesson) in day.lessons.withIndex()) {
                val place = "${DAY_NAMES[day.day - 1]} · ${index + 1}"
                if (!TIME_REGEX.matches(lesson.start) || !TIME_REGEX.matches(lesson.end)) {
                    return ValidationError(
                        day.day,
                        "$place: проверьте время ${lesson.start} – ${lesson.end} (формат 08:30)"
                    )
                }
            }

            // Конец раньше начала — разрешённый урок до следующего дня,
            // поэтому пересечения проверяем только среди «обычных» уроков.
            val normal = day.lessons.filter { minutes(it.end) > minutes(it.start) }
                .sortedBy { minutes(it.start) }
            for (i in 1 until normal.size) {
                if (minutes(normal[i].start) < minutes(normal[i - 1].end)) {
                    val place = day.lessons.indexOf(normal[i]) + 1
                    return ValidationError(
                        day.day,
                        "${DAY_NAMES[day.day - 1]} · $place: уроки пересекаются по времени"
                    )
                }
            }
        }
        return null
    }

    private fun markInvalidRows() {
        rows.forEach { row ->
            val start = row.start.text.toString().trim()
            val end = row.end.text.toString().trim()
            val invalid = !TIME_REGEX.matches(start) || !TIME_REGEX.matches(end)
            val background = if (invalid) R.drawable.field_error_bg else R.drawable.field_bg
            row.name.setBackgroundResource(background)
            row.start.setBackgroundResource(background)
            row.end.setBackgroundResource(background)
        }
    }

    private fun minutes(value: String): Int {
        val parts = value.split(":")
        return parts[0].toInt() * 60 + parts[1].toInt()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
