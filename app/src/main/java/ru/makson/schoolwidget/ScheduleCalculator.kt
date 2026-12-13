package ru.makson.schoolwidget

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.max

data class TimedLesson(val lesson: Lesson, val startMs: Long, val endMs: Long, val date: LocalDate)

/** Визуальная фаза виджета: она управляет акцентом, подписью и прогрессом. */
enum class WidgetPhase { LESSON, BREAK, BEFORE, DONE, WEEKEND, EMPTY }

data class WidgetState(
    val dayLabel: String,
    val title: String,
    val countdownLabel: String?,
    val countdownMillis: Long,
    val status: String,
    val next: String,
    val nextBoundary: Long?,
    val phase: WidgetPhase = WidgetPhase.DONE,
    val progress: Int = 0
)

object ScheduleCalculator {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun timedLessons(days: List<DaySchedule>, date: LocalDate): List<TimedLesson> {
        val own = days.firstOrNull { it.day == date.dayOfWeek.value }
            ?.lessons
            ?.mapNotNull { toTimed(it, date) }
            .orEmpty()

        // Урок, который начался вчера и заканчивается сегодня, остаётся видимым
        // после полуночи — иначе он бесследно исчезнет из виджета.
        val previousDate = date.minusDays(1)
        val overnight = days.firstOrNull { it.day == previousDate.dayOfWeek.value }
            ?.lessons
            ?.mapNotNull { lesson ->
                val start = parseTime(lesson.start) ?: return@mapNotNull null
                val end = parseTime(lesson.end) ?: return@mapNotNull null
                if (end > start) return@mapNotNull null
                TimedLesson(
                    lesson,
                    toMillis(previousDate, start),
                    toMillis(date, end),
                    previousDate
                )
            }
            .orEmpty()

        return (own + overnight).sortedBy { it.startMs }
    }

    fun compute(days: List<DaySchedule>, nowMs: Long = System.currentTimeMillis()): WidgetState {
        val zoned = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault())
        val date = zoned.toLocalDate()
        val day = date.dayOfWeek.value
        val dayLabel = "${dayShort(day)} · ${date.dayOfMonth} ${monthShort(date.monthValue)}"
        val today = timedLessons(days, date)
        val nothingScheduled = days.all { it.lessons.isEmpty() }

        val current = today.firstOrNull { nowMs >= it.startMs && nowMs < it.endMs }
        if (current != null) {
            val after = today.firstOrNull { it.startMs >= current.endMs }
            return WidgetState(
                dayLabel = dayLabel,
                title = shortName(current.lesson.name),
                countdownLabel = "До конца",
                countdownMillis = max(0L, current.endMs - nowMs),
                status = range(current) + roomOf(current.lesson),
                next = after?.let { "${shortName(it.lesson.name)}${roomOf(it.lesson)}" }
                    ?: "Последний урок сегодня",
                nextBoundary = current.endMs,
                phase = WidgetPhase.LESSON,
                progress = percent(nowMs, current.startMs, current.endMs)
            )
        }

        val upcoming = today.firstOrNull { it.startMs > nowMs }
        if (upcoming != null) {
            val previous = today.lastOrNull { it.endMs <= nowMs }
            val after = today.firstOrNull { it.startMs >= upcoming.endMs }
            return WidgetState(
                dayLabel = dayLabel,
                title = if (previous != null) "Перемена" else shortName(upcoming.lesson.name),
                countdownLabel = if (previous != null) "До урока" else "До начала",
                countdownMillis = max(0L, upcoming.startMs - nowMs),
                status = if (previous != null) {
                    "Следующий: ${shortName(upcoming.lesson.name)} · ${formatTime(upcoming.startMs)}"
                } else {
                    range(upcoming) + roomOf(upcoming.lesson)
                },
                next = after?.let { "${shortName(it.lesson.name)}${roomOf(it.lesson)}" }
                    ?: "Последний урок сегодня",
                nextBoundary = upcoming.startMs,
                phase = if (previous != null) WidgetPhase.BREAK else WidgetPhase.BEFORE,
                progress = if (previous != null) percent(nowMs, previous.endMs, upcoming.startMs) else 0
            )
        }

        val next = findNextLesson(days, date, nowMs)
        val weekend = day in 6..7 && today.isEmpty()
        return WidgetState(
            dayLabel = dayLabel,
            title = when {
                nothingScheduled -> "Расписания пока нет"
                weekend -> "Выходной"
                today.isEmpty() -> "Уроков нет"
                else -> "Уроки закончились"
            },
            countdownLabel = null,
            countdownMillis = 0L,
            status = when {
                nothingScheduled -> "Нажмите, чтобы добавить уроки"
                weekend -> "Хорошего дня"
                else -> "Все уроки на сегодня позади"
            },
            next = nextHint(next, date, nothingScheduled),
            nextBoundary = next?.startMs,
            phase = when {
                nothingScheduled -> WidgetPhase.EMPTY
                weekend -> WidgetPhase.WEEKEND
                else -> WidgetPhase.DONE
            },
            progress = 0
        )
    }

    /** Полная подпись для списка уроков в приложении. */
    fun fullLabel(lesson: Lesson): String {
        val name = lesson.name.ifBlank { "Урок" }
        return if (lesson.room.isBlank()) name else "$name · каб. ${lesson.room}"
    }

    fun formatTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime().format(timeFormatter)

    private fun shortName(name: String): String {
        val value = name.ifBlank { "Урок" }
        // Сокращаем только известные названия: пользовательский ввод не трогаем.
        return when (value) {
            "Основы безопасности и защиты Родины" -> "ОБЗР"
            "Иностранный (английский) язык" -> "Английский"
            "Вероятность и статистика" -> "Вероятность"
            else -> value
        }
    }

    private fun roomOf(lesson: Lesson): String =
        if (lesson.room.isBlank()) "" else " · каб. ${lesson.room}"

    private fun range(lesson: TimedLesson): String =
        "${formatTime(lesson.startMs)} – ${formatTime(lesson.endMs)}"

    private fun percent(nowMs: Long, startMs: Long, endMs: Long): Int {
        val duration = endMs - startMs
        if (duration <= 0) return 100
        return ((nowMs - startMs) * 100 / duration).toInt().coerceIn(0, 100)
    }

    private fun nextHint(next: TimedLesson?, today: LocalDate, nothingScheduled: Boolean): String {
        if (next == null) {
            return if (nothingScheduled) "" else "Расписание не задано"
        }
        val offset = ChronoUnit.DAYS.between(today, next.date)
        val whenLabel = when (offset) {
            0L -> "Сегодня"
            1L -> "Завтра"
            2L -> "Послезавтра"
            else -> dayShort(next.date.dayOfWeek.value)
        }
        return "$whenLabel · ${shortName(next.lesson.name)} в ${formatTime(next.startMs)}"
    }

    private fun toTimed(lesson: Lesson, date: LocalDate): TimedLesson? {
        val start = parseTime(lesson.start) ?: return null
        val end = parseTime(lesson.end) ?: return null
        val endDate = if (end <= start) date.plusDays(1) else date
        return TimedLesson(
            lesson,
            toMillis(date, start),
            toMillis(endDate, end),
            date
        )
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
