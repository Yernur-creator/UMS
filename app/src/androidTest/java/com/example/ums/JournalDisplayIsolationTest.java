package com.example.ums;
import static org.junit.Assert.*;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.UUID;
@RunWith(AndroidJUnit4.class)
public class JournalDisplayIsolationTest {
 private View find(View v,String text){if(v instanceof TextView&&((TextView)v).getText().toString().equals(text))return v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View x=find(g.getChildAt(i),text);if(x!=null)return x;}}return null;}
 @Test public void multipleGradesAppearOnSeparateCards() throws Exception {
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();Assume.assumeTrue(c.getPackageName().equals("com.example.ums.isolatedcheck"));Session.login(RolePolicy.Role.ADMIN);StudentDatabase h=new StudentDatabase(c);String tag=UUID.randomUUID().toString();h.save(new Student(0,"Демо","Журнал","display-"+tag+"@ums.invalid","IT",1));long student=0;for(Student s:h.getAllStudents())if(s.getEmail().equals("display-"+tag+"@ums.invalid"))student=s.id;assertTrue(student>0);
  GroupDatabase g=new GroupDatabase(h);g.save(new AcademicGroup(0,"Ж-"+tag,"IT",1));long group=0;for(AcademicGroup x:g.getAllGroups())if(x.name.equals("Ж-"+tag))group=x.id;g.assign(student,group);
  TeacherDatabase t=new TeacherDatabase(h);t.save(new Teacher(0,"Демо","Оқытушы","teacher-"+tag+"@ums.invalid","IT"));long teacher=0;for(Teacher x:t.getAllTeachers())if(x.getEmail().equals("teacher-"+tag+"@ums.invalid"))teacher=x.id;
  String title="Бағдарламалық қамтамасыз етудің ұзын үлгі пәні "+tag;AcademicDatabase a=new AcademicDatabase(h);a.saveSubject(new Subject(0,"DISPLAY-"+tag,title,3,"T",teacher,null));long subject=0;for(Subject x:a.getSubjects())if(x.name.equals(title))subject=x.id;a.enroll(student,subject,"T");ScheduleDatabase schedule=new ScheduleDatabase(h);schedule.save(new Lesson(0,subject,group,teacher,1,600,650,"T","D-"+tag,"","","",true));long lesson=schedule.list(group,null).get(0).id;
  JournalRepository journal=new JournalRepository(h);journal.save(lesson,student,"2026-12-14",100);journal.save(lesson,student,"2026-12-21",77);h.close();Session.loginStudent(student);
  Activity activity=InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(c,StudentPortalActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));View root=activity.findViewById(R.id.portal_root);for(int i=0;i<80&&find(root,"Журнал")==null;i++)Thread.sleep(100);assertNotNull(find(root,"Журнал"));InstrumentationRegistry.getInstrumentation().runOnMainSync(()->find(root,"Журнал").performClick());for(int i=0;i<50&&find(root,title)==null;i++)Thread.sleep(100);assertNotNull(find(root,title));View titleView=find(root,title);InstrumentationRegistry.getInstrumentation().runOnMainSync(()->((View)titleView.getParent()).performClick());for(int i=0;i<50&&find(root,"100 / 100")==null;i++)Thread.sleep(100);
  assertNotNull(find(root,"Апталық сабақ кестесі"));assertNotNull(find(root,"Күнделікті бағалар"));assertNotNull(find(root,"100 / 100"));assertNotNull(find(root,"77 / 100"));assertNotNull(find(root,"← Артқа"));InstrumentationRegistry.getInstrumentation().runOnMainSync(activity::finish);Session.logout();
 }
}
