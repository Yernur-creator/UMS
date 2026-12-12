package com.example.ums;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

public final class TeacherDatabase {
    private final StudentDatabase helper;

    public TeacherDatabase(Context context) {
        this(new StudentDatabase(context));
    }

    TeacherDatabase(StudentDatabase helper) {
        this.helper = helper;
    }

    public List<Teacher> getAllTeachers() {
        List<Teacher> teachers = new ArrayList<>();
        try (Cursor cursor = helper.getReadableDatabase().query("teachers", null, null, null,
                null, null, "last_name COLLATE NOCASE, first_name COLLATE NOCASE, id")) {
            while (cursor.moveToNext()) teachers.add(readTeacher(cursor));
        }
        return teachers;
    }

    public Teacher getTeacher(long id) {
        try (Cursor cursor = helper.getReadableDatabase().query("teachers", null, "id = ?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return cursor.moveToFirst() ? readTeacher(cursor) : null;
        }
    }

    public boolean save(Teacher teacher) {
        ContentValues values = new ContentValues();
        values.put("first_name", teacher.getFirstName());
        values.put("last_name", teacher.getLastName());
        values.put("email", teacher.getEmail());
        values.put("department", teacher.getDepartment());
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            StudentDatabase.ensureUniqueEmail(db, "teachers", teacher.getEmail(), teacher.id);
            boolean saved = teacher.id == 0 ? db.insertOrThrow("teachers", null, values) != -1
                    : db.update("teachers", values, "id = ?", new String[]{String.valueOf(teacher.id)}) == 1;
            db.setTransactionSuccessful();
            return saved;
        } finally { db.endTransaction(); }
    }

    public boolean delete(long id) {
        return helper.getWritableDatabase().delete("teachers", "id = ?", new String[]{String.valueOf(id)}) == 1;
    }

    public void close() { helper.close(); }

    private Teacher readTeacher(Cursor cursor) {
        return new Teacher(cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("first_name")),
                cursor.getString(cursor.getColumnIndexOrThrow("last_name")),
                cursor.getString(cursor.getColumnIndexOrThrow("email")),
                cursor.getString(cursor.getColumnIndexOrThrow("department")));
    }
}
