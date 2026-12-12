package com.example.ums;

public final class Lesson {
    public final long id, subjectId, groupId, teacherId;
    public final int weekday, start, end;
    public final String semester, room, subjectName, groupName, teacherName;
    public final boolean sample;

    public Lesson(long id, long subjectId, long groupId, long teacherId, int weekday, int start, int end,
                  String semester, String room, String subjectName, String groupName, String teacherName, boolean sample) {
        this.id=id; this.subjectId=subjectId; this.groupId=groupId; this.teacherId=teacherId;
        this.weekday=weekday; this.start=start; this.end=end; this.semester=semester; this.room=room;
        this.subjectName=subjectName; this.groupName=groupName; this.teacherName=teacherName; this.sample=sample;
    }
}
