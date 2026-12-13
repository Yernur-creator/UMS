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
        if (Session.role()==RolePolicy.Role.STUDENT) throw new SecurityException("All subjects restricted");
        List<Subject> result = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT s.*, t.first_name || ' ' || t.last_name AS teacher_name FROM subjects s "
                        + "JOIN teachers t ON t.id=s.teacher_id " + (Session.role()==RolePolicy.Role.TEACHER ? "WHERE EXISTS(SELECT 1 FROM offerings o WHERE o.subject_id=s.id AND o.teacher_id="+Session.teacherId()+") " : "") + "ORDER BY s.code COLLATE NOCASE", null)) {
            while (c.moveToNext()) result.add(readSubject(c));
        }
        return result;
    }

    public Subject getSubject(long id) {
        if(Session.role()==RolePolicy.Role.STUDENT) throw new SecurityException("Subject access restricted");
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT s.*, t.first_name || ' ' || t.last_name AS teacher_name FROM subjects s "
                        + "JOIN teachers t ON t.id=s.teacher_id WHERE s.id=?" + (Session.role()==RolePolicy.Role.TEACHER ? " AND EXISTS(SELECT 1 FROM offerings o WHERE o.subject_id=s.id AND o.teacher_id="+Session.teacherId()+")" : ""),
                new String[]{String.valueOf(id)})) {
            return c.moveToFirst() ? readSubject(c) : null;
        }
    }

    public boolean saveSubject(Subject subject) {
        if(!Session.canManage()) throw new SecurityException("Subject changes restricted");
        ContentValues v = new ContentValues();
        v.put("code", subject.code); v.put("name", subject.name); v.put("credits", subject.credits);
        v.put("semester", subject.semester); v.put("teacher_id", subject.teacherId);
        SQLiteDatabase db = helper.getWritableDatabase();
        return subject.id == 0 ? db.insertOrThrow("subjects", null, v) != -1
                : db.update("subjects", v, "id=?", new String[]{String.valueOf(subject.id)}) == 1;
    }

    public boolean deleteSubject(long id) {
        if(!Session.canManage()) throw new SecurityException("Subject changes restricted");
        return helper.getWritableDatabase().delete("subjects", "id=?", new String[]{String.valueOf(id)}) == 1;
    }

    public void enroll(long studentId, long subjectId, String semester) {
        if (!Session.canManage()) throw new SecurityException("Enrollment restricted");
        ContentValues v = new ContentValues();
        v.put("student_id", studentId); v.put("subject_id", subjectId); v.put("semester", semester);
        helper.getWritableDatabase().insertOrThrow("enrollments", null, v);
    }

    public boolean setGrade(long enrollmentId, Integer grade) {
        if (Session.role()==RolePolicy.Role.STUDENT) throw new SecurityException("Grade changes restricted");
        if(Session.role()==RolePolicy.Role.TEACHER) {
            try(Cursor c=helper.getReadableDatabase().rawQuery("SELECT 1 FROM enrollments e JOIN group_members m ON m.student_id=e.student_id JOIN offerings o ON o.group_id=m.group_id AND o.subject_id=e.subject_id AND o.semester=e.semester COLLATE NOCASE WHERE e.id=? AND o.teacher_id=?",new String[]{String.valueOf(enrollmentId),String.valueOf(Session.teacherId())})) { if(!c.moveToFirst())throw new SecurityException("Grade restricted"); }
        } else if(!Session.canManage()) throw new SecurityException("Grade restricted");
        ContentValues v = new ContentValues();
        if (grade == null) v.putNull("grade"); else v.put("grade", grade);
        return helper.getWritableDatabase().update("enrollments", v, "id=?",
                new String[]{String.valueOf(enrollmentId)}) == 1;
    }

    public List<Enrollment> getStudentEnrollments(long studentId) {
        if (Session.role()==RolePolicy.Role.STUDENT && !Session.canAccessStudent(studentId)) throw new SecurityException("Other student restricted");
        return getEnrollments("e.student_id=?", studentId);
    }

    public List<Enrollment> getSubjectEnrollments(long subjectId) {
        if (Session.role()==RolePolicy.Role.STUDENT) throw new SecurityException("Other students restricted");
        return getEnrollments("e.subject_id=?", subjectId);
    }

    private List<Enrollment> getEnrollments(String selection, long id) {
        List<Enrollment> result = new ArrayList<>();
        String sql = "SELECT e.id, e.student_id, e.subject_id, e.semester, e.grade, s.credits, "
                + "s.name AS subject_name, st.first_name || ' ' || st.last_name AS student_name "
                + "FROM enrollments e JOIN subjects s ON s.id=e.subject_id JOIN students st ON st.id=e.student_id "
                + "WHERE " + selection + (Session.role()==RolePolicy.Role.TEACHER ? " AND EXISTS (SELECT 1 FROM group_members gm JOIN offerings o ON o.group_id=gm.group_id AND o.subject_id=e.subject_id AND o.semester=e.semester COLLATE NOCASE WHERE gm.student_id=e.student_id AND o.teacher_id="+Session.teacherId()+")" : "") + " ORDER BY e.semester COLLATE NOCASE, s.code COLLATE NOCASE, e.id";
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
