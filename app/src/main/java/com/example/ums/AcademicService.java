package com.example.ums;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;

/** Coordinates academic reads and grade updates; callers choose the execution thread. */
public final class AcademicService implements AutoCloseable {
    private final StudentDatabase helper;
    private final AcademicDatabase academic;
    private final GroupDatabase groups;

    public AcademicService(Context context) { this(new StudentDatabase(context)); }
    AcademicService(StudentDatabase helper) {
        this.helper = helper;
        this.academic = new AcademicDatabase(helper);
        this.groups = new GroupDatabase(helper);
    }
    public static final class Result {
        private final Student student;
        private final List<Enrollment> enrollments;
        private final Double gpa;
        Result(Student student, List<Enrollment> enrollments) {
            this.student = student;
            this.enrollments = enrollments;
            this.gpa = GpaCalculator.calculate(enrollments);
        }
        public Student getStudent() { return student; }
        public List<Enrollment> getEnrollments() { return enrollments; }
        public Double getGpa() { return gpa; }
    }
    public Result studentResult(long studentId) {
        Student found = null;
        for (Student student : helper.getAllStudents()) if (student.id == studentId) { found = student; break; }
        return found == null ? null : new Result(found, academic.getStudentEnrollments(studentId));
    }
    public AcademicGroup getGroup(long id) { return groups.getGroup(id); }
    public List<Result> groupResults(long groupId) {
        List<Result> results = new ArrayList<>();
        for (Student student : groups.getMembers(groupId))
            results.add(new Result(student, academic.getStudentEnrollments(student.id)));
        return results;
    }
    public List<Subject> subjects() { return academic.getSubjects(); }
    public void enroll(long studentId, long subjectId, String semester) { academic.enroll(studentId, subjectId, semester); }
    public boolean setGrade(long enrollmentId, Integer grade) { return academic.setGrade(enrollmentId, grade); }
    @Override public void close() { helper.close(); }
}
