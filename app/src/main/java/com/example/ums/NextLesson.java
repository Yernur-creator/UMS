package com.example.ums;
import java.util.List;
public final class NextLesson {
    private NextLesson() { }
    /** Weekday is 1=Monday; upcoming means the next start, including the next week. */
    public static Lesson find(List<Lesson> lessons,int weekday,int minute) {
        Lesson best=null; int bestOffset=Integer.MAX_VALUE;
        for(Lesson lesson:lessons){int offset=(lesson.weekday-weekday)*1440+lesson.start-minute;if(offset<0)offset+=7*1440;if(offset<bestOffset){bestOffset=offset;best=lesson;}}
        return best;
    }
}
