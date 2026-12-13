package com.example.ums;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.List;

public final class GroupDatabase {
    private final StudentDatabase helper;
    public GroupDatabase(Context context) { this(new StudentDatabase(context)); }
    GroupDatabase(StudentDatabase helper) { this.helper = helper; }

    public List<AcademicGroup> getAllGroups() {
        if(Session.role()==RolePolicy.Role.STUDENT) throw new SecurityException("Group access restricted");
        List<AcademicGroup> groups = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().query("academic_groups", null, Session.role()==RolePolicy.Role.TEACHER ? "id IN (SELECT group_id FROM offerings WHERE teacher_id="+Session.teacherId()+")" : null, null,
                null, null, "name COLLATE NOCASE, id")) {
            while (c.moveToNext()) groups.add(readGroup(c));
        }
        return groups;
    }

    public AcademicGroup getGroup(long id) {
        if(Session.role()==RolePolicy.Role.STUDENT) throw new SecurityException("Group access restricted");
        try (Cursor c = helper.getReadableDatabase().query("academic_groups", null, "id = ?" + (Session.role()==RolePolicy.Role.TEACHER ? " AND id IN (SELECT group_id FROM offerings WHERE teacher_id="+Session.teacherId()+")" : ""),
                new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? readGroup(c) : null;
        }
    }

    public boolean save(AcademicGroup group) {
        if(!Session.canManage()) throw new SecurityException("Group changes restricted");
        ContentValues values = new ContentValues();
        values.put("name", group.name);
        values.put("program", group.program);
        values.put("course", group.course);
        SQLiteDatabase db = helper.getWritableDatabase();
        return group.id == 0 ? db.insertOrThrow("academic_groups", null, values) != -1
                : db.update("academic_groups", values, "id = ?", new String[]{String.valueOf(group.id)}) == 1;
    }

    // A single conditional statement prevents a concurrent assignment from racing with deletion.
    public int deleteEmptyGroup(long id) {
        if(!Session.canManage()) throw new SecurityException("Group changes restricted");
        return helper.getWritableDatabase().delete("academic_groups",
                "id = ? AND NOT EXISTS (SELECT 1 FROM group_members WHERE group_id = ?)",
                new String[]{String.valueOf(id), String.valueOf(id)});
    }

    public void assign(long studentId, Long groupId) {
        if(!Session.canManage()) throw new SecurityException("Group changes restricted");
        SQLiteDatabase db = helper.getWritableDatabase();
        if (groupId == null) {
            db.delete("group_members", "student_id = ?", new String[]{String.valueOf(studentId)});
        } else {
            ContentValues values = new ContentValues();
            values.put("student_id", studentId);
            values.put("group_id", groupId);
            if (db.insertWithOnConflict("group_members", null, values, SQLiteDatabase.CONFLICT_REPLACE) == -1)
                throw new IllegalStateException("Could not assign student to group");
        }
    }

    public List<Student> getMembers(long groupId) {
        if(Session.role()==RolePolicy.Role.STUDENT) throw new SecurityException("Group access restricted");
        List<Student> students = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT s.*, g.name AS group_name FROM students s JOIN group_members m ON m.student_id=s.id "
                        + "JOIN academic_groups g ON g.id=m.group_id WHERE g.id=? " + (Session.role()==RolePolicy.Role.TEACHER ? " AND EXISTS(SELECT 1 FROM offerings o WHERE o.group_id=g.id AND o.teacher_id="+Session.teacherId()+") " : "")
                        + "ORDER BY s.last_name COLLATE NOCASE, s.first_name COLLATE NOCASE, s.id",
                new String[]{String.valueOf(groupId)})) {
            while (c.moveToNext()) students.add(new Student(c.getLong(c.getColumnIndexOrThrow("id")),
                    c.getString(c.getColumnIndexOrThrow("first_name")), c.getString(c.getColumnIndexOrThrow("last_name")),
                    c.getString(c.getColumnIndexOrThrow("email")), c.getString(c.getColumnIndexOrThrow("major")),
                    c.getInt(c.getColumnIndexOrThrow("course")), c.getString(c.getColumnIndexOrThrow("group_name"))));
        }
        return students;
    }

    public void close() { helper.close(); }

    private AcademicGroup readGroup(Cursor c) {
        return new AcademicGroup(c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("name")), c.getString(c.getColumnIndexOrThrow("program")),
                c.getInt(c.getColumnIndexOrThrow("course")));
    }
}
