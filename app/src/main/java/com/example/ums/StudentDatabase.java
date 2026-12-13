package com.example.ums;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public final class StudentDatabase extends SQLiteOpenHelper {
    public StudentDatabase(Context context) {
        this(context, "ums.db");
    }

    StudentDatabase(Context context, String databaseName) {
        super(context.getApplicationContext(), databaseName, null, 10);
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE students (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "first_name TEXT NOT NULL, last_name TEXT NOT NULL, email TEXT NOT NULL, "
                + "major TEXT NOT NULL, course INTEGER NOT NULL CHECK(course BETWEEN 1 AND 6))");
        createTeachersTable(db);
        createGroupsTables(db);
        createAcademicTables(db);
        createScheduleTables(db);
        AuthRepository.createAccounts(db);
        SampleIdentity.createTable(db);
        AuthRepository.createStudentAccount(db);
        createJournalTables(db);
        AuthRepository.createPersonalAccounts(db);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) createTeachersTable(db);
        if (oldVersion < 3) createGroupsTables(db);
        if (oldVersion < 4) createAcademicTables(db);
        if (oldVersion < 5) createScheduleTables(db);
        if (oldVersion < 6) AuthRepository.createAccounts(db);
        if (oldVersion < 7) { SampleIdentity.createTable(db); SampleIdentity.migrateLegacy(db); }
        if (oldVersion < 8) AuthRepository.createStudentAccount(db);
        if (oldVersion < 9) createJournalTables(db);
        if (oldVersion < 10) AuthRepository.createPersonalAccounts(db);
    }

    private void createJournalTables(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE accounts ADD COLUMN teacher_id INTEGER REFERENCES teachers(id)");
        AuthRepository.bindDemoTeacher(db);
        db.execSQL("CREATE TABLE daily_grades (lesson_id INTEGER NOT NULL REFERENCES lessons(id) ON DELETE RESTRICT, student_id INTEGER NOT NULL REFERENCES students(id) ON DELETE RESTRICT, lesson_date TEXT NOT NULL, grade INTEGER NOT NULL CHECK(grade BETWEEN 0 AND 100), PRIMARY KEY(lesson_id,student_id,lesson_date))");
    }
    private void createScheduleTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE offerings (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL REFERENCES subjects(id) ON DELETE RESTRICT, group_id INTEGER NOT NULL REFERENCES academic_groups(id) ON DELETE RESTRICT, teacher_id INTEGER NOT NULL REFERENCES teachers(id) ON DELETE RESTRICT, semester TEXT NOT NULL COLLATE NOCASE, UNIQUE(subject_id,group_id,teacher_id,semester))");
        db.execSQL("CREATE TABLE lessons (id INTEGER PRIMARY KEY AUTOINCREMENT, offering_id INTEGER NOT NULL REFERENCES offerings(id) ON DELETE RESTRICT, weekday INTEGER NOT NULL CHECK(weekday BETWEEN 1 AND 7), start_min INTEGER NOT NULL CHECK(start_min BETWEEN 0 AND 1439), end_min INTEGER NOT NULL CHECK(end_min BETWEEN 1 AND 1440 AND end_min > start_min), room TEXT NOT NULL COLLATE NOCASE, is_sample INTEGER NOT NULL DEFAULT 0 CHECK(is_sample IN (0,1)))");
        db.execSQL("CREATE TABLE sample_links (kind TEXT NOT NULL, sample_key TEXT NOT NULL, row_id INTEGER NOT NULL, PRIMARY KEY(kind,sample_key))");
        String conflict = "EXISTS (SELECT 1 FROM lessons l JOIN offerings old ON old.id=l.offering_id JOIN offerings fresh ON fresh.id=NEW.offering_id WHERE l.id != NEW.id AND l.weekday=NEW.weekday AND l.start_min < NEW.end_min AND NEW.start_min < l.end_min AND (old.group_id=fresh.group_id OR old.teacher_id=fresh.teacher_id OR l.room=NEW.room COLLATE NOCASE))";
        db.execSQL("CREATE TRIGGER lessons_no_overlap_insert BEFORE INSERT ON lessons WHEN " + conflict + " BEGIN SELECT RAISE(ABORT, 'schedule_conflict'); END");
        db.execSQL("CREATE TRIGGER lessons_no_overlap_update BEFORE UPDATE ON lessons WHEN " + conflict + " BEGIN SELECT RAISE(ABORT, 'schedule_conflict'); END");
    }

    private void createAcademicTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE subjects (id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT NOT NULL COLLATE NOCASE UNIQUE, "
                + "name TEXT NOT NULL, credits INTEGER NOT NULL CHECK(credits > 0), semester TEXT NOT NULL, "
                + "teacher_id INTEGER NOT NULL REFERENCES teachers(id) ON DELETE RESTRICT)");
        db.execSQL("CREATE TABLE enrollments (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "student_id INTEGER NOT NULL REFERENCES students(id) ON DELETE RESTRICT, "
                + "subject_id INTEGER NOT NULL REFERENCES subjects(id) ON DELETE RESTRICT, "
                + "semester TEXT NOT NULL COLLATE NOCASE, grade INTEGER CHECK(grade BETWEEN 0 AND 100), "
                + "UNIQUE(student_id, subject_id, semester))");
        db.execSQL("CREATE INDEX enrollments_subject_idx ON enrollments(subject_id)");
    }

    private void createGroupsTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE academic_groups (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL COLLATE NOCASE UNIQUE, program TEXT NOT NULL, "
                + "course INTEGER NOT NULL CHECK(course BETWEEN 1 AND 6))");
        db.execSQL("CREATE TABLE group_members (student_id INTEGER PRIMARY KEY "
                + "REFERENCES students(id) ON DELETE CASCADE, group_id INTEGER NOT NULL "
                + "REFERENCES academic_groups(id) ON DELETE RESTRICT)");
        db.execSQL("CREATE INDEX group_members_group_idx ON group_members(group_id)");
    }

    private void createTeachersTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE teachers (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "first_name TEXT NOT NULL, last_name TEXT NOT NULL, "
                + "email TEXT NOT NULL, department TEXT NOT NULL)");
    }

    public List<Student> getAllStudents() {
        if (Session.role()==RolePolicy.Role.STUDENT) throw new SecurityException("Student list is restricted");
        List<Student> students = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().rawQuery("SELECT s.*, g.name AS group_name FROM students s "
                + "LEFT JOIN group_members m ON m.student_id = s.id "
                + "LEFT JOIN academic_groups g ON g.id = m.group_id "
                + (Session.role()==RolePolicy.Role.TEACHER ? "WHERE EXISTS(SELECT 1 FROM group_members gm JOIN offerings o ON o.group_id=gm.group_id WHERE gm.student_id=s.id AND o.teacher_id="+Session.teacherId()+") " : "") + "ORDER BY s.last_name COLLATE NOCASE, s.first_name COLLATE NOCASE, s.id", null)) {
            while (cursor.moveToNext()) students.add(readStudent(cursor));
        }
        return students;
    }

    public Student getStudent(long id) {
        if (Session.role()==RolePolicy.Role.STUDENT && !Session.canAccessStudent(id)) throw new SecurityException("Student record is restricted");
        try (Cursor cursor = getReadableDatabase().rawQuery("SELECT s.*, g.name AS group_name FROM students s LEFT JOIN group_members m ON m.student_id=s.id LEFT JOIN academic_groups g ON g.id=m.group_id WHERE s.id=?" + (Session.role()==RolePolicy.Role.TEACHER ? " AND EXISTS(SELECT 1 FROM offerings o WHERE o.group_id=m.group_id AND o.teacher_id="+Session.teacherId()+")" : ""),new String[]{String.valueOf(id)})) {
            return cursor.moveToFirst() ? readStudent(cursor) : null;
        }
    }

    public boolean save(Student student) {
        if(!Session.canManage()) throw new SecurityException("Student changes restricted");
        ContentValues values = new ContentValues();
        values.put("first_name", student.getFirstName());
        values.put("last_name", student.getLastName());
        values.put("email", student.getEmail());
        values.put("major", student.getMajor());
        values.put("course", student.course);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ensureUniqueEmail(db, "students", student.getEmail(), student.id);
            long id=student.id; boolean saved;
            if(id==0){id=db.insertOrThrow("students",null,values);saved=id!=-1;if(saved)AuthRepository.ensurePersonalAccount(db,"STUDENT",id,student.getFirstName(),student.getLastName());}
            else saved=db.update("students",values,"id = ?",new String[]{String.valueOf(id)})==1;
            db.setTransactionSuccessful();
            return saved;
        } finally { db.endTransaction(); }
    }

    static void ensureUniqueEmail(SQLiteDatabase db, String table, String email, long id) {
        try (Cursor c = db.rawQuery("SELECT 1 FROM " + table + " WHERE email = ? COLLATE NOCASE AND id != ? LIMIT 1",
                new String[]{email.trim(), String.valueOf(id)})) {
            if (c.moveToFirst()) throw new SQLiteConstraintException("duplicate_email");
        }
    }

    public boolean delete(long id) {
        if(!Session.canManage()) throw new SecurityException("Student changes restricted");
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
            AuthRepository.removePersonalAccount(db,"STUDENT",id);
            boolean deleted=db.delete("students","id = ?",new String[]{String.valueOf(id)})==1;
            if(deleted)db.setTransactionSuccessful();return deleted;
        }finally{db.endTransaction();}
    }

    private Student readStudent(Cursor cursor) {
        return new Student(cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("first_name")),
                cursor.getString(cursor.getColumnIndexOrThrow("last_name")),
                cursor.getString(cursor.getColumnIndexOrThrow("email")),
                cursor.getString(cursor.getColumnIndexOrThrow("major")),
                cursor.getInt(cursor.getColumnIndexOrThrow("course")),
                cursor.getColumnIndex("group_name") < 0 ? null : cursor.getString(cursor.getColumnIndexOrThrow("group_name")));
    }
}
