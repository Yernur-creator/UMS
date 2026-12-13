package com.example.ums;

import static org.junit.Assert.*;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.List;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class DailyJournalIsolationTest {
    private Context context(){Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();Assume.assumeTrue(c.getPackageName().equals("com.example.ums.isolatedcheck"));return c;}
    private void denied(Runnable action){try{action.run();fail("access allowed");}catch(SecurityException expected){}}
    @Test public void teacherWritesStudentReadsOnlyOwnGrade(){
        Context c=context();Session.login(RolePolicy.Role.ADMIN);StudentDatabase db=new StudentDatabase(c,"journal_"+UUID.randomUUID()+".db");
        db.save(new Student(0,"A","First","a@journal.invalid","IT",1));db.save(new Student(0,"B","Second","b@journal.invalid","IT",1));List<Student> ss=db.getAllStudents();long a=ss.get(0).id,b=ss.get(1).id;
        GroupDatabase groups=new GroupDatabase(db);groups.save(new AcademicGroup(0,"J","IT",1));long group=groups.getAllGroups().get(0).id;groups.assign(a,group);groups.assign(b,group);
        TeacherDatabase teachers=new TeacherDatabase(db);teachers.save(new Teacher(0,"Teacher","One","one@journal.invalid","IT"));teachers.save(new Teacher(0,"Teacher","Two","two@journal.invalid","IT"));List<Teacher> ts=teachers.getAllTeachers();long teacher=ts.get(0).id,other=ts.get(1).id;
        AcademicDatabase academic=new AcademicDatabase(db);academic.saveSubject(new Subject(0,"J1","Programming",3,"T",teacher,null));long subject=academic.getSubjects().get(0).id;academic.enroll(a,subject,"T");academic.enroll(b,subject,"T");
        ScheduleDatabase schedule=new ScheduleDatabase(db);schedule.save(new Lesson(0,subject,group,teacher,1,600,650,"T","A","","","",false));long lesson=schedule.list(group,null).get(0).id;
        JournalRepository journal=new JournalRepository(db);Session.loginTeacher(teacher);assertEquals(2,journal.roster(lesson,"2026-12-14").size());journal.save(lesson,a,"2026-12-14",0);assertEquals(Integer.valueOf(0),journal.roster(lesson,"2026-12-14").get(0).grade);journal.save(lesson,a,"2026-12-14",83);journal.save(lesson,b,"2026-12-14",91);journal.save(lesson,a,"2026-12-21",77);
        try{journal.save(lesson,a,"2026-12-15",80);fail();}catch(IllegalArgumentException expected){}try{journal.save(lesson,a,"2026-12-14",101);fail();}catch(IllegalArgumentException expected){}
        Session.loginTeacher(other);assertTrue(academic.getSubjects().isEmpty());assertTrue(groups.getAllGroups().isEmpty());assertTrue(academic.getStudentEnrollments(a).isEmpty());denied(()->academic.setGrade(academic.getStudentEnrollments(a).isEmpty()?1:academic.getStudentEnrollments(a).get(0).id,20));denied(()->groups.assign(a,group));denied(()->journal.roster(lesson,"2026-12-14"));denied(()->journal.save(lesson,a,"2026-12-14",10));
        Session.loginStudent(a);assertEquals(2,journal.studentGrades(a).size());assertEquals(2,journal.studentSubjectGrades(a,subject).size());assertEquals("2026-12-21",journal.studentSubjectGrades(a,subject).get(0).date);assertEquals(77,journal.studentSubjectGrades(a,subject).get(0).grade);denied(()->journal.studentSubjectGrades(b,subject));denied(()->journal.studentSubjectGrades(a,subject+10000));assertTrue(journal.studentGrades(a).toString().contains("83 / 100"));denied(()->journal.studentGrades(b));denied(()->journal.save(lesson,a,"2026-12-14",10));assertNull(academic.getStudentEnrollments(a).get(0).grade);
        Session.logout();db.close();
    }
    @Test public void originalDatabaseMigrationPreservesRows() throws Exception {
        Context c=context();String name="migration_"+UUID.randomUUID()+".db";java.io.File dest=c.getDatabasePath(name);dest.getParentFile().mkdirs();
        java.io.InputStream fixture;try{fixture=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("journal-v8.db");}catch(java.io.IOException missing){Assume.assumeNoException("Isolated database fixture not provided",missing);return;}
        try(java.io.InputStream in=fixture;java.io.OutputStream out=new java.io.FileOutputStream(dest)){byte[] bytes=new byte[8192];int n;while((n=in.read(bytes))!=-1)out.write(bytes,0,n);}
        SQLiteDatabase before=SQLiteDatabase.openDatabase(dest.getPath(),null,SQLiteDatabase.OPEN_READONLY);String[] tables={"students","teachers","academic_groups","group_members","subjects","enrollments","offerings","lessons"};java.util.Map<String,String> snapshots=new java.util.HashMap<>();
        for(String table:tables)snapshots.put(table,dump(before,table));assertEquals(8,before.getVersion());before.close();StudentDatabase helper=new StudentDatabase(c,name);SQLiteDatabase after=helper.getWritableDatabase();assertEquals(10,after.getVersion());
        for(String table:tables)assertEquals(table,snapshots.get(table),dump(after,table));try(android.database.Cursor cur=after.rawQuery("PRAGMA integrity_check",null)){assertTrue(cur.moveToFirst());assertEquals("ok",cur.getString(0));}
        try(android.database.Cursor cur=after.rawQuery("SELECT a.teacher_id,t.first_name,t.last_name FROM accounts a JOIN teachers t ON t.id=a.teacher_id WHERE a.username='teacher'",null)){assertTrue(cur.moveToFirst());assertEquals("М.",cur.getString(1));assertEquals("Алайдарова",cur.getString(2));}
        helper.close();
    }
    private String dump(SQLiteDatabase db,String table){StringBuilder s=new StringBuilder();try(android.database.Cursor c=db.rawQuery("SELECT * FROM "+table+" ORDER BY rowid",null)){while(c.moveToNext()){for(int i=0;i<c.getColumnCount();i++)s.append(c.getType(i)==android.database.Cursor.FIELD_TYPE_BLOB?java.util.Arrays.toString(c.getBlob(i)):c.getString(i)).append('|');s.append('\n');}}return s.toString();}
}
