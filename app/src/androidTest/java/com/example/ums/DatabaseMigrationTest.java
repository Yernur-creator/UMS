package com.example.ums;

import static org.junit.Assert.*;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.UUID;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class DatabaseMigrationTest {
    private Context context;
    private String testDatabaseName;
    private String testDatabasePath;

    @Before public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getContext();
        Context target = InstrumentationRegistry.getInstrumentation().getTargetContext();
        testDatabaseName = "migration_" + UUID.randomUUID() + ".db";
        testDatabasePath = context.getDatabasePath(testDatabaseName).getAbsolutePath();
        assertNotEquals(target.getPackageName(), context.getPackageName());
        assertFalse(testDatabasePath.startsWith(target.getDatabasePath("ums.db").getParent() + "/"));
        SQLiteDatabase db = context.openOrCreateDatabase(testDatabaseName, Context.MODE_PRIVATE, null);
        db.execSQL("CREATE TABLE students (id INTEGER PRIMARY KEY AUTOINCREMENT, first_name TEXT NOT NULL, "
                + "last_name TEXT NOT NULL, email TEXT NOT NULL, major TEXT NOT NULL, "
                + "course INTEGER NOT NULL CHECK(course BETWEEN 1 AND 6))");
        db.execSQL("INSERT INTO students (first_name,last_name,email,major,course) VALUES "
                + "('Test','Student','student@example.com','Math',2)");
        db.setVersion(1);
        db.close();
    }

    @After public void tearDown() {
        if (context != null && testDatabaseName != null) context.deleteDatabase(testDatabaseName);
    }

    @Test public void versionFourMigrationPreservesPeopleGroupsAndGrades() {
        SQLiteDatabase old = context.openOrCreateDatabase(testDatabaseName, Context.MODE_PRIVATE, null);
        old.execSQL("CREATE TABLE teachers(id INTEGER PRIMARY KEY AUTOINCREMENT, first_name TEXT NOT NULL, last_name TEXT NOT NULL, email TEXT NOT NULL, department TEXT NOT NULL)");
        old.execSQL("CREATE TABLE academic_groups(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL COLLATE NOCASE UNIQUE, program TEXT NOT NULL, course INTEGER NOT NULL)");
        old.execSQL("CREATE TABLE group_members(student_id INTEGER PRIMARY KEY REFERENCES students(id), group_id INTEGER NOT NULL REFERENCES academic_groups(id))");
        old.execSQL("CREATE TABLE subjects(id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT NOT NULL COLLATE NOCASE UNIQUE, name TEXT NOT NULL, credits INTEGER NOT NULL, semester TEXT NOT NULL, teacher_id INTEGER NOT NULL REFERENCES teachers(id))");
        old.execSQL("CREATE TABLE enrollments(id INTEGER PRIMARY KEY AUTOINCREMENT, student_id INTEGER NOT NULL REFERENCES students(id), subject_id INTEGER NOT NULL REFERENCES subjects(id), semester TEXT NOT NULL COLLATE NOCASE, grade INTEGER, UNIQUE(student_id,subject_id,semester))");
        old.execSQL("INSERT INTO teachers VALUES(1,'Teacher','Existing','teacher@example.com','IT')");
        old.execSQL("INSERT INTO academic_groups VALUES(1,'OLD-GROUP','IT',2)");
        old.execSQL("INSERT INTO group_members VALUES(1,1)");
        old.execSQL("INSERT INTO subjects VALUES(1,'OLD','Old subject',3,'old-term',1)");
        old.execSQL("INSERT INTO enrollments VALUES(1,1,1,'old-term',83)");
        old.setVersion(4);
        old.close();
        StudentDatabase helper = new StudentDatabase(context, testDatabasePath);
        assertEquals("OLD-GROUP", helper.getAllStudents().get(0).getGroupName());
        assertEquals(1, new TeacherDatabase(helper).getAllTeachers().size());
        assertEquals(Integer.valueOf(83), new AcademicDatabase(helper).getStudentEnrollments(1).get(0).grade);
        new SampleSeeder(helper).run();
        assertEquals("OLD-GROUP", helper.getAllStudents().get(0).getGroupName());
        assertEquals(Integer.valueOf(83), new AcademicDatabase(helper).getStudentEnrollments(1).get(0).grade);
        helper.close();
    }

    @Test public void sampleImportIsRepeatableAndScheduleConstraintsProtectData() {
        StudentDatabase helper = new StudentDatabase(context, testDatabasePath);
        SampleSeeder seed = new SampleSeeder(helper);
        SampleSeeder.Result result = seed.run();
        assertEquals(52, result.lessons);
        assertEquals(2, result.skipped);
        GroupDatabase groups = new GroupDatabase(helper);
        for (AcademicGroup group : groups.getAllGroups()) assertEquals(20, groups.getMembers(group.id).size());
        assertEquals(61, helper.getAllStudents().size()); // One pre-existing unassigned student.
        int before = new AcademicDatabase(helper).getSubjects().size();
        seed.run();
        assertEquals(61, helper.getAllStudents().size());
        assertEquals(before, new AcademicDatabase(helper).getSubjects().size());
        ScheduleDatabase schedule = new ScheduleDatabase(helper);
        assertEquals(52, schedule.list(null, null).size());
        Lesson first = schedule.list(null, null).get(0);
        assertFalse(schedule.list(first.groupId, null).isEmpty());
        assertFalse(schedule.list(null, first.teacherId).isEmpty());
        assertFalse(schedule.list(first.groupId, first.teacherId).isEmpty());
        for (Lesson lesson : schedule.list(first.groupId, null)) assertEquals(first.groupId, lesson.groupId);
        for (Lesson lesson : schedule.list(null, first.teacherId)) assertEquals(first.teacherId, lesson.teacherId);
        for (Lesson lesson : schedule.list(first.groupId, first.teacherId)) {
            assertEquals(first.groupId, lesson.groupId);
            assertEquals(first.teacherId, lesson.teacherId);
        }
        Lesson overlap = new Lesson(0, first.subjectId, first.groupId, first.teacherId,
                first.weekday, first.start, first.end, first.semester, "different room", "", "", "", false);
        try { schedule.save(overlap); fail("group and teacher conflict accepted"); }
        catch (android.database.sqlite.SQLiteConstraintException expected) { }
        helper.close();
    }

    @Test public void versionThreeMigrationPreservesExistingDataAndAcademicConstraints() {
        SQLiteDatabase db = context.openOrCreateDatabase(testDatabaseName, Context.MODE_PRIVATE, null);
        db.execSQL("CREATE TABLE teachers (id INTEGER PRIMARY KEY AUTOINCREMENT, first_name TEXT NOT NULL, last_name TEXT NOT NULL, email TEXT NOT NULL, department TEXT NOT NULL)");
        db.execSQL("CREATE TABLE academic_groups (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL COLLATE NOCASE UNIQUE, program TEXT NOT NULL, course INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE group_members (student_id INTEGER PRIMARY KEY REFERENCES students(id) ON DELETE CASCADE, group_id INTEGER NOT NULL REFERENCES academic_groups(id) ON DELETE RESTRICT)");
        db.execSQL("CREATE INDEX group_members_group_idx ON group_members(group_id)");
        db.execSQL("INSERT INTO teachers VALUES (1,'Teacher','Test','t@example.com','IT')");
        db.execSQL("INSERT INTO academic_groups VALUES (1,'IS-1','IT',1)");
        db.execSQL("INSERT INTO group_members VALUES (1,1)");
        db.setVersion(3);
        db.close();

        StudentDatabase helper = new StudentDatabase(context, testDatabasePath);
        AcademicDatabase academic = new AcademicDatabase(helper);
        assertEquals("IS-1", helper.getAllStudents().get(0).getGroupName());
        assertEquals(1, new TeacherDatabase(helper).getAllTeachers().size());
        assertEquals(1, new GroupDatabase(helper).getMembers(1).size());
        assertTrue(academic.saveSubject(new Subject(0,"CS1","Programming",3,"2026",1,null)));
        Subject subject = academic.getSubjects().get(0);
        academic.enroll(1, subject.id, "2026");
        try { academic.enroll(1, subject.id, "2026"); fail("duplicate accepted"); }
        catch (android.database.sqlite.SQLiteConstraintException expected) { }
        academic.enroll(1, subject.id, "2027");
        assertEquals(2, academic.getStudentEnrollments(1).size());
        assertTrue(academic.setGrade(academic.getStudentEnrollments(1).get(0).id, 0));
        try { academic.deleteSubject(subject.id); fail("subject with enrollments deleted"); }
        catch (android.database.sqlite.SQLiteConstraintException expected) { }
        try { new TeacherDatabase(helper).delete(1); fail("teacher with subject deleted"); }
        catch (android.database.sqlite.SQLiteConstraintException expected) { }
        try { helper.delete(1); fail("student with enrollments deleted"); }
        catch (android.database.sqlite.SQLiteConstraintException expected) { }
        helper.close();
        StudentDatabase reopened = new StudentDatabase(context, testDatabasePath);
        assertEquals("IS-1", reopened.getAllStudents().get(0).getGroupName());
        assertEquals(2, new AcademicDatabase(reopened).getStudentEnrollments(1).size());
        assertEquals(1, new TeacherDatabase(reopened).getAllTeachers().size());
        reopened.close();
    }

    @Test public void versionTwoMigrationPreservesPeopleAndEnforcesGroupRules() {
        SQLiteDatabase oldDb = context.openOrCreateDatabase(testDatabaseName, Context.MODE_PRIVATE, null);
        oldDb.execSQL("CREATE TABLE teachers (id INTEGER PRIMARY KEY AUTOINCREMENT, first_name TEXT NOT NULL, "
                + "last_name TEXT NOT NULL, email TEXT NOT NULL, department TEXT NOT NULL)");
        oldDb.execSQL("INSERT INTO teachers (first_name,last_name,email,department) VALUES "
                + "('Test','Teacher','teacher@example.com','Math')");
        oldDb.setVersion(2);
        oldDb.close();

        StudentDatabase students = new StudentDatabase(context, testDatabasePath);
        TeacherDatabase teachers = new TeacherDatabase(students);
        GroupDatabase groups = new GroupDatabase(students);
        Student existing = students.getAllStudents().get(0);
        assertNull(existing.getGroupName());
        assertEquals(1, teachers.getAllTeachers().size());
        assertTrue(groups.save(new AcademicGroup(0, "IS-2401", "IT", 2)));
        AcademicGroup group = groups.getAllGroups().get(0);
        try {
            groups.save(new AcademicGroup(0, "is-2401", "IT", 2));
            fail("Duplicate group name accepted");
        } catch (android.database.sqlite.SQLiteConstraintException expected) { }
        groups.assign(existing.id, group.id);
        assertEquals(group.name, students.getAllStudents().get(0).getGroupName());
        assertEquals(1, groups.getMembers(group.id).size());
        assertEquals(0, groups.deleteEmptyGroup(group.id));
        students.close();

        StudentDatabase reopened = new StudentDatabase(context, testDatabasePath);
        GroupDatabase reopenedGroups = new GroupDatabase(reopened);
        assertEquals(group.name, reopened.getAllStudents().get(0).getGroupName());
        assertEquals(1, new TeacherDatabase(reopened).getAllTeachers().size());
        reopenedGroups.assign(existing.id, null);
        assertEquals(1, reopenedGroups.deleteEmptyGroup(group.id));
        assertEquals(1, reopened.getAllStudents().size());
        reopened.close();
    }

    @Test public void migrationPreservesStudentsAndTeacherCrudPersists() {
        StudentDatabase students = new StudentDatabase(context, testDatabasePath);
        assertEquals(1, students.getAllStudents().size());
        assertEquals("Student", students.getAllStudents().get(0).getLastName());

        TeacherDatabase teachers = new TeacherDatabase(students);
        assertTrue(teachers.getAllTeachers().isEmpty());
        assertTrue(teachers.save(new Teacher(0, "Test", "Teacher", "teacher@example.com", "Math")));
        Teacher added = teachers.getAllTeachers().get(0);
        assertTrue(teachers.save(new Teacher(added.id, "Updated", added.getLastName(), added.getEmail(), "Physics")));
        teachers.close();

        StudentDatabase reopened = new StudentDatabase(context, testDatabasePath);
        TeacherDatabase reopenedTeachers = new TeacherDatabase(reopened);
        assertEquals("Student", reopened.getAllStudents().get(0).getLastName());
        assertEquals("Updated", reopenedTeachers.getTeacher(added.id).getFirstName());
        assertEquals("Physics", reopenedTeachers.getTeacher(added.id).getDepartment());
        assertTrue(reopenedTeachers.delete(added.id));
        assertTrue(reopenedTeachers.getAllTeachers().isEmpty());
        assertEquals(1, reopened.getAllStudents().size());
        reopenedTeachers.close();
    }
}
