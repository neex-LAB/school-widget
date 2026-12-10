package ru.makson.schoolwidget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Lesson(val name: String, val start: String, val end: String)

data class DaySchedule(val day: Int, val lessons: List<Lesson>)

object ScheduleStore {
    private const val PREFS_NAME = "school_widget"
    private const val KEY_DAYS = "days_json"

    // Demo data. Replace with the real timetable from "Моя школа" once it is provided.
    private val demoDays: List<DaySchedule> = listOf(
        1 to listOf(
            Lesson("Математика", "08:30", "09:15"),
            Lesson("Русский язык", "09:25", "10:10"),
            Lesson("Литература", "10:20", "11:05"),
            Lesson("Физика", "11:20", "12:05"),
            Lesson("Информатика", "12:15", "13:00"),
            Lesson("Физкультура", "13:10", "13:55")
        ),
        2 to listOf(
            Lesson("Математика", "08:30", "09:15"),
            Lesson("Русский язык", "09:25", "10:10"),
            Lesson("История", "10:20", "11:05"),
            Lesson("Химия", "11:20", "12:05"),
            Lesson("Английский язык", "12:15", "13:00")
        ),
        3 to listOf(
            Lesson("Биология", "08:30", "09:15"),
            Lesson("Математика", "09:25", "10:10"),
            Lesson("География", "10:20", "11:05"),
            Lesson("Русский язык", "11:20", "12:05"),
            Lesson("Информатика", "12:15", "13:00")
        ),
        4 to listOf(
            Lesson("Физика", "08:30", "09:15"),
            Lesson("Английский язык", "09:25", "10:10"),
            Lesson("Математика", "10:20", "11:05"),
            Lesson("Литература", "11:20", "12:05"),
            Lesson("Обществознание", "12:15", "13:00")
        ),
        5 to listOf(
            Lesson("Русский язык", "08:30", "09:15"),
            Lesson("Математика", "09:25", "10:10"),
            Lesson("История", "10:20", "11:05"),
            Lesson("Химия", "11:20", "12:05"),
            Lesson("Физкультура", "12:15", "13:00")
        ),
        6 to emptyList(),
        7 to emptyList()
    ).map { (day, lessons) -> DaySchedule(day, lessons) }

    fun load(context: Context): List<DaySchedule> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DAYS, null) ?: return demoDays
        return try {
            parse(JSONObject(raw))
        } catch (e: Exception) {
            demoDays
        }
    }

    fun save(context: Context, days: List<DaySchedule>) {
        val json = encode(days).toString()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DAYS, json)
            .apply()
    }

    private fun encode(days: List<DaySchedule>): JSONObject {
        val array = JSONArray()
        for (day in days) {
            val lessonsArray = JSONArray()
            for (lesson in day.lessons) {
                lessonsArray.put(
                    JSONObject()
                        .put("name", lesson.name)
                        .put("start", lesson.start)
                        .put("end", lesson.end)
                )
            }
            array.put(JSONObject().put("day", day.day).put("lessons", lessonsArray))
        }
        return JSONObject().put("days", array)
    }

    private fun parse(root: JSONObject): List<DaySchedule> {
        val array = root.optJSONArray("days") ?: return demoDays
        val result = mutableListOf<DaySchedule>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val day = obj.optInt("day", 1)
            val lessons = mutableListOf<Lesson>()
            val lessonsArray = obj.optJSONArray("lessons")
            if (lessonsArray != null) {
                for (j in 0 until lessonsArray.length()) {
                    val lesson = lessonsArray.getJSONObject(j)
                    lessons.add(
                        Lesson(
                            lesson.optString("name"),
                            lesson.optString("start"),
                            lesson.optString("end")
                        )
                    )
                }
            }
            result.add(DaySchedule(day, lessons))
        }
        return if (result.isEmpty()) demoDays else result
    }
}
