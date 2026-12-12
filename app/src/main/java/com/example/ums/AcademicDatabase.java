package com.example.ums;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.List;

public final class AcademicDatabase {
    private final StudentDatabase helper;
    public AcademicDatabase(Context context) { this(new StudentDatabase(context)); }
    AcademicDatabase(StudentDatabase helper) { this.helper = helper; }

    public List<Subject> getSubjects() {
        List<Subject> result = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT s.*, t.first_name || ' ' || t.last_name AS teacher_name FROM subjects s "
                        + "JOIN teachers t ON t.id=s.teacher_id ORDER BY s.code COLLATE NOCASE", null)) {
            while (c.moveToNext()) result.add(readSubject(c));
        }
        return result;
    }

    public Subject getSubject(long id) {
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT s.*, t.first_name || ' ' || t.last_name AS teacher_name FROM subjects s "
                        + "JOIN teachers t ON t.id=s.teacher_id WHERE s.id=?",
                new String[]{String.valueOf(id)})) {
            return c.moveToFirst() ? readSubject(c) : null;
        }
    }

    public boolean saveSubject(Subject subject) {
        ContentValues v = new ContentValues();
        v.put("code", subject.code); v.put("name", subject.name); v.put("credits", subject.credits);
        v.put("semester", subject.semester); v.put("teacher_id", subject.teacherId);
        SQLiteDatabase db = helper.getWritableDatabase();
        return subject.id == 0 ? db.insertOrThrow("subjects", null, v) != -1
                : db.update("subjects", v, "id=?", new String[]{String.valueOf(subject.id)}) == 1;
    }

    public boolean deleteSubject(long id) {
        return helper.getWritableDatabase().delete("subjects", "id=?", new String[]{String.valueOf(id)}) == 1;
    }

    public void enroll(long studentId, long subjectId, String semester) {
        ContentValues v = new ContentValues();
        v.put("student_id", studentId); v.put("subject_id", subjectId); v.put("semester", semester);
        helper.getWritableDatabase().insertOrThrow("enrollments", null, v);
    }

    public boolean setGrade(long enrollmentId, Integer grade) {
        ContentValues v = new ContentValues();
        if (grade == null) v.putNull("grade"); else v.put("grade", grade);
        return helper.getWritableDatabase().update("enrollments", v, "id=?",
                new String[]{String.valueOf(enrollmentId)}) == 1;
    }

    public List<Enrollment> getStudentEnrollments(long studentId) {
        return getEnrollments("e.student_id=?", studentId);
    }

    public List<Enrollment> getSubjectEnrollments(long subjectId) {
        return getEnrollments("e.subject_id=?", subjectId);
    }

    private List<Enrollment> getEnrollments(String selection, long id) {
        List<Enrollment> result = new ArrayList<>();
        String sql = "SELECT e.id, e.student_id, e.subject_id, e.semester, e.grade, s.credits, "
                + "s.code || ' · ' || s.name AS subject_name, st.first_name || ' ' || st.last_name AS student_name "
                + "FROM enrollments e JOIN subjects s ON s.id=e.subject_id JOIN students st ON st.id=e.student_id "
                + "WHERE " + selection + " ORDER BY e.semester COLLATE NOCASE, s.code COLLATE NOCASE, e.id";
        try (Cursor c = helper.getReadableDatabase().rawQuery(sql, new String[]{String.valueOf(id)})) {
            while (c.moveToNext()) {
                int gradeIndex = c.getColumnIndexOrThrow("grade");
                result.add(new Enrollment(c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getLong(c.getColumnIndexOrThrow("student_id")), c.getLong(c.getColumnIndexOrThrow("subject_id")),
                        c.getString(c.getColumnIndexOrThrow("student_name")), c.getString(c.getColumnIndexOrThrow("subject_name")),
                        c.getInt(c.getColumnIndexOrThrow("credits")), c.getString(c.getColumnIndexOrThrow("semester")),
                        c.isNull(gradeIndex) ? null : c.getInt(gradeIndex)));
            }
        }
        return result;
    }

    public void close() { helper.close(); }
    private Subject readSubject(Cursor c) {
        return new Subject(c.getLong(c.getColumnIndexOrThrow("id")), c.getString(c.getColumnIndexOrThrow("code")),
                c.getString(c.getColumnIndexOrThrow("name")), c.getInt(c.getColumnIndexOrThrow("credits")),
                c.getString(c.getColumnIndexOrThrow("semester")), c.getLong(c.getColumnIndexOrThrow("teacher_id")),
                c.getString(c.getColumnIndexOrThrow("teacher_name")));
    }
}
