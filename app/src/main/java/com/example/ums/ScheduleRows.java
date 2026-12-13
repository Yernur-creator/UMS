package com.example.ums;

import java.util.ArrayList;
import java.util.List;

/** Display rows retain the actual lesson, rather than relying on a list position. */
final class ScheduleRows {
    static final class Row {
        final int day;
        final Lesson lesson;
        final boolean emptyDay;
        Row(int day, Lesson lesson, boolean emptyDay) { this.day=day; this.lesson=lesson; this.emptyDay=emptyDay; }
    }
    static List<Row> from(List<Lesson> lessons) {
        List<Row> rows=new ArrayList<>();
        if (lessons.isEmpty()) return rows;
        for (int day=1; day<=7; day++) {
            boolean hasLessons=false;
            for (Lesson lesson:lessons) if (lesson.weekday==day) { hasLessons=true; break; }
            rows.add(new Row(day,null,!hasLessons));
            for (Lesson lesson:lessons) if (lesson.weekday==day) rows.add(new Row(day,lesson,false));
        }
        return rows;
    }
}
