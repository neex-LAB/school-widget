package ru.makson.schoolwidget;

import org.junit.BeforeClass;
import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ScheduleCalculatorTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7).with(DayOfWeek.MONDAY);

    @BeforeClass
    public static void setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    private static long ms(LocalDate date, int hour, int minute) {
        return date.atTime(hour, minute).atZone(ZoneOffset.UTC).toInstant().toEpochMilli();
    }

    private static List<DaySchedule> days() {
        return Arrays.asList(
                new DaySchedule(1, Arrays.asList(
                        new Lesson("Музыка", "09:00", "09:40", "32"),
                        new Lesson("История", "09:55", "10:35", "19"))),
                new DaySchedule(2, Collections.singletonList(
                        new Lesson("Русский язык", "09:00", "09:40", "33")))
        );
    }

    @Test
    public void duringLesson_showsCountdownAndProgress() {
        WidgetState state = ScheduleCalculator.INSTANCE.compute(days(), ms(MONDAY, 9, 15));
        assertEquals(WidgetPhase.LESSON, state.getPhase());
        assertEquals("Музыка", state.getTitle());
        assertEquals("До конца", state.getCountdownLabel());
        assertEquals(1_500_000L, state.getCountdownMillis());
        assertEquals(Long.valueOf(ms(MONDAY, 9, 40)), state.getNextBoundary());
        assertEquals("История · каб. 19", state.getNext());
        assertTrue(state.getProgress() >= 37 && state.getProgress() <= 38);
    }

    @Test
    public void break_showsNextLessonAndBreakProgress() {
        WidgetState state = ScheduleCalculator.INSTANCE.compute(days(), ms(MONDAY, 9, 45));
        assertEquals(WidgetPhase.BREAK, state.getPhase());
        assertEquals("Перемена", state.getTitle());
        assertEquals("До урока", state.getCountdownLabel());
        assertEquals(Long.valueOf(ms(MONDAY, 9, 55)), state.getNextBoundary());
        assertEquals("Следующий: История · 09:55", state.getStatus());
    }

    @Test
    public void beforeFirstLesson_showsBeforePhase() {
        WidgetState state = ScheduleCalculator.INSTANCE.compute(days(), ms(MONDAY, 8, 50));
        assertEquals(WidgetPhase.BEFORE, state.getPhase());
        assertEquals("Музыка", state.getTitle());
        assertEquals("До начала", state.getCountdownLabel());
        assertEquals(0, state.getProgress());
    }

    @Test
    public void afterLessons_showsTomorrowHint() {
        WidgetState state = ScheduleCalculator.INSTANCE.compute(days(), ms(MONDAY, 15, 0));
        assertEquals(WidgetPhase.DONE, state.getPhase());
        assertEquals("Уроки закончились", state.getTitle());
        assertEquals(null, state.getCountdownLabel());
        assertEquals("Завтра · Русский язык в 09:00", state.getNext());
        assertEquals(Long.valueOf(ms(MONDAY.plusDays(1), 9, 0)), state.getNextBoundary());
    }

    @Test
    public void weekend_showsWeekendPhase() {
        LocalDate saturday = MONDAY.plusDays(5);
        WidgetState state = ScheduleCalculator.INSTANCE.compute(days(), ms(saturday, 12, 0));
        assertEquals(WidgetPhase.WEEKEND, state.getPhase());
        assertEquals("Выходной", state.getTitle());
        assertEquals("Послезавтра · Музыка в 09:00", state.getNext());
    }

    @Test
    public void emptySchedule_showsEmptyPhase() {
        List<DaySchedule> empty = Arrays.asList(
                new DaySchedule(1, Collections.emptyList()),
                new DaySchedule(2, Collections.emptyList()),
                new DaySchedule(3, Collections.emptyList()),
                new DaySchedule(4, Collections.emptyList()),
                new DaySchedule(5, Collections.emptyList()),
                new DaySchedule(6, Collections.emptyList()),
                new DaySchedule(7, Collections.emptyList()));
        WidgetState state = ScheduleCalculator.INSTANCE.compute(empty, ms(MONDAY, 12, 0));
        assertEquals(WidgetPhase.EMPTY, state.getPhase());
        assertEquals("Расписания пока нет", state.getTitle());
        assertEquals("", state.getNext());
    }

    @Test
    public void lessonCrossingMidnight_isKept() {
        List<DaySchedule> overnight = Collections.singletonList(new DaySchedule(1,
                Collections.singletonList(new Lesson("Ночная практика", "23:00", "01:00", ""))));
        WidgetState state = ScheduleCalculator.INSTANCE.compute(overnight, ms(MONDAY, 23, 30));
        assertEquals(WidgetPhase.LESSON, state.getPhase());
        assertEquals("Ночная практика", state.getTitle());
        assertEquals(5_400_000L, state.getCountdownMillis());
    }

    @Test
    public void overnightLesson_isStillVisibleAfterMidnight() {
        List<DaySchedule> overnight = Collections.singletonList(new DaySchedule(1,
                Collections.singletonList(new Lesson("Ночная практика", "23:00", "01:00", ""))));
        WidgetState state = ScheduleCalculator.INSTANCE.compute(overnight,
                ms(MONDAY.plusDays(1), 0, 30));
        assertEquals(WidgetPhase.LESSON, state.getPhase());
        assertEquals("Ночная практика", state.getTitle());
        assertEquals(1_800_000L, state.getCountdownMillis());
    }
}
