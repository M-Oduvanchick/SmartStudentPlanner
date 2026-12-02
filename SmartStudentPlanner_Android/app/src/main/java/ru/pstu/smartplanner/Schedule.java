package ru.pstu.smartplanner;

import androidx.annotation.Keep;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Keep
final class Schedule {
    Group group;
    String starts_on;
    Integer first_week_number;
    List<Lesson> lessons;

    List<Lesson> on(LocalDate day) {
        List<Lesson> result = new ArrayList<>();
        LocalDate start = starts_on == null ? null : LocalDate.parse(starts_on);
        if (start != null && day.isBefore(start)) {
            return result;
        }

        Long week = start == null || first_week_number == null ? null :
                first_week_number + ChronoUnit.WEEKS.between(mondayOf(start), mondayOf(day));
        for (Lesson lesson : lessons) {
            if (lesson.weekday == day.getDayOfWeek().getValue() && lesson.matchesWeek(week)) {
                result.add(lesson);
            }
        }
        result.sort(Comparator.comparing(lesson -> lesson.start_time));
        return result;
    }

    private static LocalDate mondayOf(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    @Keep
    static final class Group {
        String name;
    }

    @Keep
    static final class Document {
        String title;
        String url;
        String filename;
    }

    @Keep
    static final class Lesson {
        String id;
        int weekday;
        String start_time;
        String end_time;
        String week_pattern;
        String subject;
        String details;
        String teacher;
        String room;
        String building;
        Integer subgroup;

        boolean matchesWeek(Long week) {
            if (week == null || "every".equals(week_pattern)) {
                return true;
            }
            return (week % 2 == 0 ? "even" : "odd").equals(week_pattern);
        }
    }
}
