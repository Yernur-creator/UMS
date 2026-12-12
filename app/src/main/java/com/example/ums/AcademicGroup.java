package com.example.ums;

public final class AcademicGroup {
    public final long id;
    public final String name, program;
    public final int course;

    public AcademicGroup(long id, String name, String program, int course) {
        this.id = id;
        this.name = name;
        this.program = program;
        this.course = course;
    }
}
