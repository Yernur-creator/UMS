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
public class SampleIdentityTest {
 private StudentDatabase fresh(){Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();Assume.assumeTrue(c.getPackageName().equals("com.example.ums.isolatedcheck"));return new StudentDatabase(c,"identity_"+UUID.randomUUID()+".db");}
 @Test public void verifiedSamplesChangeAndSecondRunDoesNotDuplicate(){StudentDatabase h=fresh();SQLiteDatabase d=h.getWritableDatabase();
  d.execSQL("INSERT INTO academic_groups(id,name,program,course) VALUES(1,'IT-624','IT',3),(2,'3ПО-624','IT',3)");
  d.execSQL("INSERT INTO students(id,first_name,last_name,email,major,course) VALUES(1,'Айдана','Ахметова','sample-g0-0@ums.invalid','ПО-разработчик',3)");
  d.execSQL("INSERT INTO group_members(student_id,group_id) VALUES(1,2)");
  d.execSQL("INSERT INTO teachers(id,first_name,last_name,email,department) VALUES(1,'А.','Мұхамедин','sample-teacher-5@ums.invalid','Үлгі дерек')");
  d.beginTransaction();try{SampleIdentity.migrateLegacy(d);d.setTransactionSuccessful();}finally{d.endTransaction();}
  try(Cursor c=d.rawQuery("SELECT last_name,email FROM teachers WHERE id=1",null)){assertTrue(c.moveToFirst());assertEquals("Мұхаммадин",c.getString(0));assertEquals("a.mukhammadin.sample@ums.invalid",c.getString(1));}
  try(Cursor c=d.rawQuery("SELECT email FROM students WHERE id=1",null)){assertTrue(c.moveToFirst());assertTrue(SampleIdentity.isSampleEmail(c.getString(0)));}
  SampleIdentity.migrateLegacy(d);try(Cursor c=d.rawQuery("SELECT count(*) FROM sample_entities",null)){assertTrue(c.moveToFirst());assertEquals(2,c.getInt(0));}h.close();}
 @Test public void targetGroupConflictDoesNotRename(){StudentDatabase h=fresh();SQLiteDatabase d=h.getWritableDatabase();
  d.execSQL("INSERT INTO academic_groups(name,program,course) VALUES('IT-624','IT',1),('3ПО-824','IT',1)");
  try{SampleIdentity.migrateLegacy(d);fail("conflict accepted");}catch(IllegalStateException expected){}
  try(Cursor c=d.rawQuery("SELECT count(*) FROM academic_groups WHERE name IN ('IT-624','3ПО-824')",null)){assertTrue(c.moveToFirst());assertEquals(2,c.getInt(0));}h.close();}
}
