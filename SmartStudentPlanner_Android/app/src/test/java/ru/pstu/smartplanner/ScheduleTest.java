package ru.pstu.smartplanner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.util.Arrays;

public class ScheduleTest {
    @Test
    public void filtersByWeekdayAndSemesterWeekAndOrdersByTime() {
        Schedule.Lesson everyWeek = lesson(1, "11:00:00", "every");
        Schedule.Lesson odd = lesson(1, "08:00:00", "odd");
        Schedule.Lesson even = lesson(1, "09:00:00", "even");
        Schedule schedule = new Schedule();
        schedule.starts_on = "2026-09-01"; // Tuesday of the first study week.
        schedule.first_week_number = 1;
        schedule.lessons = Arrays.asList(everyWeek, odd, even, lesson(3, "13:00:00", "every"));

        assertTrue(schedule.on(LocalDate.of(2026, 8, 31)).isEmpty());
        assertTrue(schedule.on(LocalDate.of(2026, 9, 1)).isEmpty());
        assertEquals(Arrays.asList(even, everyWeek), schedule.on(LocalDate.of(2026, 9, 7)));
        assertEquals(Arrays.asList(odd, everyWeek), schedule.on(LocalDate.of(2026, 9, 14)));
    }

    @Test
    public void retainsBothWeekPatternsWhenNumberIsUnknown() {
        Schedule.Lesson odd = lesson(1, "08:00:00", "odd");
        Schedule.Lesson even = lesson(1, "09:00:00", "even");
        Schedule schedule = new Schedule();
        schedule.lessons = Arrays.asList(even, odd);

        assertEquals(Arrays.asList(odd, even), schedule.on(LocalDate.of(2026, 9, 14)));
    }

    private static Schedule.Lesson lesson(int weekday, String time, String week) {
        Schedule.Lesson lesson = new Schedule.Lesson();
        lesson.weekday = weekday;
        lesson.start_time = time;
        lesson.week_pattern = week;
        return lesson;
    }
}
