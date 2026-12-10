package ru.makson.schoolwidget;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class ScheduleCalculatorTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);

    private static final List<DaySchedule> DAYS = Arrays.asList(
            new DaySchedule(1, Arrays.asList(
                    new Lesson("Математика", "08:30", "09:15"),
                    new Lesson("Физика", "09:25", "10:10")
            )),
            new DaySchedule(2, Collections.emptyList()),
            new DaySchedule(3, Collections.emptyList()),
            new DaySchedule(4, Collections.emptyList()),
            new DaySchedule(5, Collections.emptyList()),
            new DaySchedule(6, Collections.emptyList()),
            new DaySchedule(7, Collections.emptyList())
    );

    @Test
    public void beforeFirstLesson() {
        WidgetState state = ScheduleCalculator.INSTANCE.compute(DAYS, ms(MONDAY, 8, 0));
        assertEquals("Математика", state.getTitle());
        assertEquals("Начало через", state.getCountdownLabel());
        assertEquals(30 * 60 * 1000L, state.getCountdownMillis());
        assertEquals(ms(MONDAY, 8, 30), state.getNextBoundary());
    }

    @Test
    public void duringLesson() {
        WidgetState state = ScheduleCalculator.INSTANCE.compute(DAYS, ms(MONDAY, 8, 45));
        assertEquals("Математика", state.getTitle());
        assertEquals("До звонка", state.getCountdownLabel());
        assertEquals(30 * 60 * 1000L, state.getCountdownMillis());
        assertEquals(ms(MONDAY, 9, 15), state.getNextBoundary());
    }

    @Test
    public void duringBreak() {
        WidgetState state = ScheduleCalculator.INSTANCE.compute(DAYS, ms(MONDAY, 9, 20));
        assertEquals("Перемена", state.getTitle());
        assertEquals("До урока", state.getCountdownLabel());
        assertEquals(5 * 60 * 1000L, state.getCountdownMillis());
        assertEquals("Следующий: Физика · 09:25", state.getStatus());
    }

    @Test
    public void afterLastLesson() {
        WidgetState state = ScheduleCalculator.INSTANCE.compute(DAYS, ms(MONDAY, 11, 0));
        assertEquals("Уроки закончились", state.getTitle());
        assertEquals(null, state.getCountdownLabel());
        assertEquals(ms(MONDAY.plusDays(7), 8, 30), state.getNextBoundary());
    }

    @Test
    public void weekend() {
        WidgetState state = ScheduleCalculator.INSTANCE.compute(DAYS, ms(MONDAY.plusDays(5), 10, 0));
        assertEquals("Выходной", state.getTitle());
    }

    private static long ms(LocalDate date, int hour, int minute) {
        return LocalDateTime.of(date, LocalTime.of(hour, minute))
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli();
    }
}
