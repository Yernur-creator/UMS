package com.example.ums;

public final class Enrollment {
    public final long id, studentId, subjectId;
    public final String studentName, subjectName, semester;
    public final int credits;
    public final Integer grade;
    public Enrollment(long id, long studentId, long subjectId, String studentName, String subjectName,
                      int credits, String semester, Integer grade) {
        this.id = id; this.studentId = studentId; this.subjectId = subjectId;
        this.studentName = studentName; this.subjectName = subjectName;
        this.credits = credits; this.semester = semester; this.grade = grade;
    }
}
