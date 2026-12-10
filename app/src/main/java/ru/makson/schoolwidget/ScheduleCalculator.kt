package ru.makson.schoolwidget

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max

data class TimedLesson(val lesson: Lesson, val startMs: Long, val endMs: Long)

data class WidgetState(
    val dayLabel: String,
    val title: String,
    val countdownLabel: String?,
    val countdownMillis: Long,
    val status: String,
    val next: String,
    val nextBoundary: Long?
)

object ScheduleCalculator {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun timedLessons(days: List<DaySchedule>, date: LocalDate): List<TimedLesson> =
        days.firstOrNull { it.day == date.dayOfWeek.value }
            ?.lessons
            ?.mapNotNull { toTimed(it, date) }
            ?.sortedBy { it.startMs }
            ?: emptyList()

    fun compute(days: List<DaySchedule>, nowMs: Long = System.currentTimeMillis()): WidgetState {
        val zoned = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault())
        val date = zoned.toLocalDate()
        val day = date.dayOfWeek.value
        val dayLabel = "${dayShort(day)} · ${date.dayOfMonth} ${monthShort(date.monthValue)}"
        val today = timedLessons(days, date)

        val current = today.firstOrNull { nowMs >= it.startMs && nowMs < it.endMs }
        if (current != null) {
            val after = today.firstOrNull { it.startMs >= current.endMs }
            return WidgetState(
                dayLabel = dayLabel,
                title = label(current.lesson),
                countdownLabel = "До звонка",
                countdownMillis = max(0L, current.endMs - nowMs),
                status = "${formatTime(current.startMs)} – ${formatTime(current.endMs)}",
                next = after?.let { "Далее: ${label(it.lesson)}" } ?: "Последний урок сегодня",
                nextBoundary = current.endMs
            )
        }

        val upcoming = today.firstOrNull { it.startMs > nowMs }
        if (upcoming != null) {
            val isBreak = today.any { it.endMs <= nowMs }
            val following = today.firstOrNull { it.startMs > upcoming.startMs }
            return WidgetState(
                dayLabel = dayLabel,
                title = if (isBreak) "Перемена" else label(upcoming.lesson),
                countdownLabel = if (isBreak) "До урока" else "Начало через",
                countdownMillis = max(0L, upcoming.startMs - nowMs),
                status = if (isBreak) {
                    "Следующий: ${label(upcoming.lesson)} · ${formatTime(upcoming.startMs)}"
                } else {
                    "${formatTime(upcoming.startMs)} – ${formatTime(upcoming.endMs)}"
                },
                next = following?.let { "Далее: ${label(it.lesson)}" } ?: "Последний урок сегодня",
                nextBoundary = upcoming.startMs
            )
        }

        val next = findNextLesson(days, date, nowMs)
        val weekend = day in 6..7 && today.isEmpty()
        return WidgetState(
            dayLabel = dayLabel,
            title = when {
                weekend -> "Выходной"
                today.isEmpty() -> "Уроков нет"
                else -> "Уроки закончились"
            },
            countdownLabel = null,
            countdownMillis = 0L,
            status = if (weekend) "Хорошего дня" else "Все уроки на сегодня позади",
            next = next?.let { "Следующий: ${label(it.lesson)} в ${formatTime(it.startMs)}" }
                ?: "Расписание не задано",
            nextBoundary = next?.startMs
        )
    }

    private fun label(lesson: Lesson): String {
        val name = lesson.name.ifBlank { "Урок" }
        return if (lesson.room.isBlank()) name else "$name · каб. ${lesson.room}"
    }

    fun formatTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime().format(timeFormatter)

    private fun toTimed(lesson: Lesson, date: LocalDate): TimedLesson? {
        val start = parseTime(lesson.start) ?: return null
        val end = parseTime(lesson.end) ?: return null
        return TimedLesson(lesson, toMillis(date, start), toMillis(date, end))
    }

    private fun parseTime(value: String): LocalTime? = try {
        val parts = value.split(":")
        if (parts.size != 2) null else LocalTime.of(parts[0].toInt(), parts[1].toInt())
    } catch (e: Exception) {
        null
    }

    private fun toMillis(date: LocalDate, time: LocalTime): Long =
        LocalDateTime.of(date, time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun findNextLesson(
        days: List<DaySchedule>,
        date: LocalDate,
        nowMs: Long
    ): TimedLesson? {
        for (offset in 1..14) {
            val day = date.plusDays(offset.toLong())
            for (lesson in timedLessons(days, day)) {
                if (lesson.startMs > nowMs) return lesson
            }
        }
        return null
    }

    private fun dayShort(day: Int): String = when (day) {
        1 -> "ПН"
        2 -> "ВТ"
        3 -> "СР"
        4 -> "ЧТ"
        5 -> "ПТ"
        6 -> "СБ"
        else -> "ВС"
    }

    private fun monthShort(month: Int): String = when (month) {
        1 -> "ЯНВ"
        2 -> "ФЕВ"
        3 -> "МАР"
        4 -> "АПР"
        5 -> "МАЙ"
        6 -> "ИЮН"
        7 -> "ИЮЛ"
        8 -> "АВГ"
        9 -> "СЕН"
        10 -> "ОКТ"
        11 -> "НОЯ"
        else -> "ДЕК"
    }
}
