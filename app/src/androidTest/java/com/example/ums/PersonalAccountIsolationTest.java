package com.example.ums;
import static org.junit.Assert.*;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.UUID;
@RunWith(AndroidJUnit4.class)
public class PersonalAccountIsolationTest {
 @Test public void migrateAuthenticateAndEnforceIdentity() throws Exception {
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();Assume.assumeTrue(c.getPackageName().equals("com.example.ums.isolatedcheck"));
  String name="personal_"+UUID.randomUUID()+".db";java.io.File dest=c.getDatabasePath(name);dest.getParentFile().mkdirs();
  java.io.InputStream input;try{input=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("personal-v9.db");}catch(java.io.IOException e){Assume.assumeNoException(e);return;}
  try(java.io.InputStream in=input;java.io.OutputStream out=new java.io.FileOutputStream(dest)){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);}
  String[] tables={"students","teachers","academic_groups","group_members","subjects","enrollments","offerings","lessons","daily_grades"};java.util.Map<String,String> before=new java.util.HashMap<>();
  SQLiteDatabase original=SQLiteDatabase.openDatabase(dest.getPath(),null,SQLiteDatabase.OPEN_READONLY);for(String t:tables)before.put(t,dump(original,t));original.close();
  StudentDatabase db=new StudentDatabase(c,name);SQLiteDatabase sql=db.getWritableDatabase();assertEquals(10,sql.getVersion());for(String t:tables)assertEquals(t,before.get(t),dump(sql,t));
  assertEquals(61,count(sql,"students"));assertEquals(15,count(sql,"teachers"));assertEquals(76,count(sql,"personal_accounts"));assertEquals(79,count(sql,"accounts"));
  AuthRepository auth=new AuthRepository(db);assertEquals(RolePolicy.Role.ADMIN,auth.authenticate("admin","Admin2026!".toCharArray()));
  String[] students=names(sql,"STUDENT"),teachers=names(sql,"TEACHER");
  for(int i=0;i<2;i++){assertEquals(RolePolicy.Role.STUDENT,auth.authenticate(students[i],(students[i]+"2026!").toCharArray()));long id=auth.studentIdFor(students[i]);Session.loginStudent(id);assertEquals(id,db.getStudent(id).id);final long other=auth.studentIdFor(students[1-i]);try{db.getStudent(other);fail();}catch(SecurityException expected){}}
  for(int i=0;i<2;i++){assertEquals(RolePolicy.Role.TEACHER,auth.authenticate(teachers[i],(teachers[i]+"2026!").toCharArray()));assertTrue(auth.teacherIdFor(teachers[i])>0);}
  try(Cursor x=sql.rawQuery("SELECT p.username,o.teacher_id,l.id,l.weekday,m.student_id FROM personal_accounts p JOIN offerings o ON o.teacher_id=p.person_id JOIN lessons l ON l.offering_id=o.id JOIN group_members m ON m.group_id=o.group_id JOIN enrollments e ON e.student_id=m.student_id AND e.subject_id=o.subject_id AND e.semester=o.semester COLLATE NOCASE WHERE p.role='TEACHER' LIMIT 1",null)){
   assertTrue(x.moveToFirst());String teacherLogin=x.getString(0);long tid=x.getLong(1),lesson=x.getLong(2),student=x.getLong(4);int weekday=x.getInt(3);
   assertEquals(RolePolicy.Role.TEACHER,auth.authenticate(teacherLogin,(teacherLogin+"2026!").toCharArray()));Session.loginTeacher(tid);
   java.util.Calendar date=java.util.Calendar.getInstance();while(((date.get(java.util.Calendar.DAY_OF_WEEK)+5)%7)+1!=weekday)date.add(java.util.Calendar.DAY_OF_MONTH,1);String day=new java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US).format(date.getTime());
   JournalRepository journal=new JournalRepository(db);journal.save(lesson,student,day,87);Session.loginStudent(student);assertNotNull(db.getStudent(student).getGroupName());assertTrue(journal.studentGrades(student).toString().contains("87 / 100"));
   try{journal.save(lesson,student,day,99);fail();}catch(SecurityException expected){}
  }
  try{auth.authenticate(students[0],"wrong".toCharArray());fail();}catch(AuthenticationException expected){}
  Session.login(RolePolicy.Role.ADMIN);db.save(new Student(0,"Айдана","Ахметова","test-duplicate@ums.invalid","IT",3));db.save(new Student(0,"Айдана","Ахметова","test-duplicate2@ums.invalid","IT",3));assertEquals(78,count(sql,"personal_accounts"));
  try(Cursor x=sql.rawQuery("SELECT username FROM personal_accounts WHERE role='STUDENT' AND person_id IN (SELECT id FROM students WHERE email IN ('test-duplicate@ums.invalid','test-duplicate2@ums.invalid')) ORDER BY username",null)){assertEquals(2,x.getCount());x.moveToFirst();String a=x.getString(0);x.moveToNext();String b=x.getString(0);assertNotEquals(a,b);assertEquals(RolePolicy.Role.STUDENT,auth.authenticate(a,(a+"2026!").toCharArray()));assertEquals(RolePolicy.Role.STUDENT,auth.authenticate(b,(b+"2026!").toCharArray()));}
  AuthRepository.syncPersonalAccounts(sql);assertEquals(78,count(sql,"personal_accounts"));Session.logout();db.close();
 }
 private String dump(SQLiteDatabase db,String table){StringBuilder out=new StringBuilder();try(Cursor c=db.rawQuery("SELECT * FROM "+table+" ORDER BY rowid",null)){while(c.moveToNext()){for(int i=0;i<c.getColumnCount();i++)out.append(c.getString(i)).append('|');out.append('\n');}}return out.toString();}
 private int count(SQLiteDatabase db,String table){try(Cursor c=db.rawQuery("SELECT count(*) FROM "+table,null)){c.moveToFirst();return c.getInt(0);}}
 private String[] names(SQLiteDatabase db,String role){try(Cursor c=db.rawQuery("SELECT username FROM personal_accounts WHERE role=? ORDER BY person_id LIMIT 2",new String[]{role})){assertEquals(2,c.getCount());c.moveToFirst();String a=c.getString(0);c.moveToNext();return new String[]{a,c.getString(0)};}}
}
