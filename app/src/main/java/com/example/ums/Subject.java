package com.example.ums;

public final class Subject {
    public final long id, teacherId;
    public final String code, name, semester, teacherName;
    public final int credits;
    public Subject(long id, String code, String name, int credits, String semester, long teacherId, String teacherName) {
        this.id = id; this.code = code; this.name = name; this.credits = credits;
        this.semester = semester; this.teacherId = teacherId; this.teacherName = teacherName;
    }
}
