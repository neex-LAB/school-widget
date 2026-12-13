package ru.makson.schoolwidget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Lesson(val name: String, val start: String, val end: String, val room: String = "")

data class DaySchedule(val day: Int, val lessons: List<Lesson>)

object ScheduleStore {
    private const val PREFS_NAME = "school_widget"
    private const val KEY_DAYS = "days_json"

    // Расписание, введённое пользователем вручную.
    // Bell schedule: 09:00-09:40, 09:55-10:35, 10:55-11:35, 11:50-12:30,
    //                12:45-13:25, 13:35-14:15, 14:20-15:00.
    private val demoDays: List<DaySchedule> = listOf(
        1 to listOf(
            Lesson("Музыка", "09:00", "09:40", "32"),
            Lesson("История", "09:55", "10:35", "19"),
            Lesson("Химия", "10:55", "11:35", "28"),
            Lesson("Основы безопасности и защиты Родины", "11:50", "12:30", "72"),
            Lesson("Иностранный (английский) язык", "12:45", "13:25", "20"),
            Lesson("История", "13:35", "14:15", "19"),
            Lesson("Литература", "14:20", "15:00", "33")
        ),
        2 to listOf(
            Lesson("Русский язык", "09:00", "09:40", "33"),
            Lesson("Физика", "09:55", "10:35", "27"),
            Lesson("Химия", "10:55", "11:35", "28"),
            Lesson("Основы безопасности и защиты Родины", "11:50", "12:30", "72"),
            Lesson("Биология", "12:45", "13:25", "28"),
            Lesson("Информатика", "13:35", "14:15", "14"),
            Lesson("Черчение", "14:20", "15:00", "32")
        ),
        3 to listOf(
            Lesson("Музыка", "09:00", "09:40", "32"),
            Lesson("История", "09:55", "10:35", "19"),
            Lesson("Алгебра", "10:55", "11:35", "31"),
            Lesson("Химия", "11:50", "12:30", "28"),
            Lesson("География", "12:45", "13:25", "30"),
            Lesson("Русский язык", "13:35", "14:15", "33"),
            Lesson("Иностранный (английский) язык", "14:20", "15:00", "20")
        ),
        4 to listOf(
            Lesson("Русский язык", "09:00", "09:40", "33"),
            Lesson("Физика", "09:55", "10:35", "27"),
            Lesson("География", "10:55", "11:35", "30"),
            Lesson("Геометрия", "11:50", "12:30", "31"),
            Lesson("Биология", "12:45", "13:25", "28")
        ),
        5 to listOf(
            Lesson("Литература", "09:55", "10:35", "33"),
            Lesson("Алгебра", "10:55", "11:35", "31"),
            Lesson("Иностранный (английский) язык", "11:50", "12:30", "31"),
            Lesson("Вероятность и статистика", "12:45", "13:25", "31"),
            Lesson("Труд (технология)", "13:35", "14:15", "12")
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
            .commit()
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
                        .put("room", lesson.room)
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
            if (day !in 1..7 || result.any { it.day == day }) continue
            val lessons = mutableListOf<Lesson>()
            val lessonsArray = obj.optJSONArray("lessons")
            if (lessonsArray != null) {
                for (j in 0 until lessonsArray.length()) {
                    val lesson = lessonsArray.getJSONObject(j)
                    lessons.add(
                        Lesson(
                            lesson.optString("name"),
                            lesson.optString("start"),
                            lesson.optString("end"),
                            lesson.optString("room")
                        )
                    )
                }
            }
            result.add(DaySchedule(day, lessons))
        }
        return if (result.isEmpty()) demoDays else result
    }
}
