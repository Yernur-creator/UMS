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
public class StudentPortalIsolationTest {
 private Context target(){Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();Assume.assumeTrue(c.getPackageName().equals("com.example.ums.isolatedcheck"));return c;}
 private void denied(Runnable action){try{action.run();fail("Access accepted");}catch(SecurityException expected){}}
 @Test public void studentOnlySeesOwnDataAndCannotChange() {
  Context c=target();Session.login(RolePolicy.Role.ADMIN);StudentDatabase h=new StudentDatabase(c,"portal_"+UUID.randomUUID()+".db");
  h.save(new Student(0,"Test","One","one@example.invalid","IT",1));h.save(new Student(0,"Test","Two","two@example.invalid","IT",1));long a=h.getAllStudents().get(0).id,b=h.getAllStudents().get(1).id;
  GroupDatabase g=new GroupDatabase(h);g.save(new AcademicGroup(0,"A","IT",1));g.save(new AcademicGroup(0,"B","IT",1));long ga=g.getAllGroups().get(0).id,gb=g.getAllGroups().get(1).id;g.assign(a,ga);g.assign(b,gb);
  TeacherDatabase teachers=new TeacherDatabase(h);teachers.save(new Teacher(0,"T","T","t@example.invalid","IT"));long t=teachers.getAllTeachers().get(0).id;
  AcademicDatabase academic=new AcademicDatabase(h);academic.saveSubject(new Subject(0,"X","Subject",3,"Term",t,null));long s=academic.getSubjects().get(0).id;academic.enroll(a,s,"Term");academic.enroll(b,s,"Term");long e=academic.getStudentEnrollments(a).get(0).id;
  ScheduleDatabase schedule=new ScheduleDatabase(h);schedule.save(new Lesson(0,s,ga,t,1,600,650,"Term","A","","","",false));
  Session.loginStudent(a);assertEquals(a,h.getStudent(a).id);assertEquals(1,academic.getStudentEnrollments(a).size());assertEquals(1,schedule.list(ga,null).size());
  denied(()->h.getStudent(b));denied(h::getAllStudents);denied(()->teachers.getTeacher(t));denied(()->academic.getStudentEnrollments(b));denied(()->academic.getSubjectEnrollments(s));denied(()->academic.setGrade(e,90));denied(()->academic.enroll(a,s,"T2"));denied(()->schedule.list(gb,null));denied(()->schedule.list(null,null));denied(()->schedule.delete(1));denied(()->g.assign(a,gb));
  Session.logout();h.close();
 }
 private boolean contains(View view,String text){if(view instanceof TextView && ((TextView)view).getText().toString().contains(text))return true;if(view instanceof ViewGroup){ViewGroup g=(ViewGroup)view;for(int i=0;i<g.getChildCount();i++)if(contains(g.getChildAt(i),text))return true;}return false;}
 @Test public void ungroupedStudentSeesEmptyStates() throws Exception {
  Context c=target();Session.login(RolePolicy.Role.ADMIN);StudentDatabase h=new StudentDatabase(c);String email="empty-"+UUID.randomUUID()+"@example.invalid";h.save(new Student(0,"Empty","Student",email,"IT",1));long id=0;for(Student s:h.getAllStudents())if(s.getEmail().equals(email))id=s.id;h.close();assertTrue(id>0);
  Session.loginStudent(id);Activity a=InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(c,StudentPortalActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  for(int i=0;i<50&&!contains(a.findViewById(R.id.portal_root),"Empty Student");i++)Thread.sleep(100);
  assertTrue(contains(a.findViewById(R.id.portal_root),c.getString(R.string.portal_no_gpa)));
  InstrumentationRegistry.getInstrumentation().runOnMainSync(()->a.findViewById(R.id.nav_subjects).performClick());assertTrue(contains(a.findViewById(R.id.portal_root),c.getString(R.string.empty_enrollments)));
  InstrumentationRegistry.getInstrumentation().runOnMainSync(()->a.findViewById(R.id.nav_schedule).performClick());assertTrue(contains(a.findViewById(R.id.portal_root),c.getString(R.string.portal_no_group)));
  InstrumentationRegistry.getInstrumentation().runOnMainSync(a::finish);Session.logout();
 }
}
