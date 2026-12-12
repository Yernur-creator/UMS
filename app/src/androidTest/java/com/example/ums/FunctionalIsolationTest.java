package com.example.ums;

import static org.junit.Assert.*;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteConstraintException;
import android.widget.EditText;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.Test;
import org.junit.Assume;
import org.junit.runner.RunWith;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class FunctionalIsolationTest {
    private StudentDatabase helper;
    private Context context;
    @Before public void setup() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        // Never run these tests against the user's main application package.
        Assume.assumeTrue("Requires the isolatedcheck application ID",
                "com.example.ums.isolatedcheck".equals(context.getPackageName()));
        Session.login(RolePolicy.Role.ADMIN);
        helper = new StudentDatabase(context, "functional_" + UUID.randomUUID() + ".db");
    }
    private void rejected(Runnable action) {
        try { action.run(); fail("Expected SQLite constraint"); }
        catch (SQLiteConstraintException expected) { }
    }
    @Test public void peopleGroupsSubjectsEnrollmentAndGpa() {
        TeacherDatabase teachers=new TeacherDatabase(helper); GroupDatabase groups=new GroupDatabase(helper); AcademicDatabase academic=new AcademicDatabase(helper);
        assertTrue(helper.save(new Student(0,"Test","Student","student@example.test","IT",2)));
        long student=helper.getAllStudents().get(0).id;
        rejected(()->helper.save(new Student(0,"Other","Student","STUDENT@example.test","IT",2)));
        assertTrue(helper.save(new Student(student,"Updated","Student","student@example.test","IT",3)));
        assertEquals("Updated",helper.getStudent(student).getFirstName());
        assertTrue(teachers.save(new Teacher(0,"Test","Teacher","teacher@example.test","IT")));
        long teacher=teachers.getAllTeachers().get(0).id;
        rejected(()->teachers.save(new Teacher(0,"Other","Teacher","TEACHER@example.test","IT")));
        assertTrue(teachers.save(new Teacher(teacher,"Updated","Teacher","teacher@example.test","IT")));
        assertEquals("Updated",teachers.getTeacher(teacher).getFirstName());
        assertTrue(groups.save(new AcademicGroup(0,"G1","IT",2))); long group=groups.getAllGroups().get(0).id;
        assertTrue(groups.save(new AcademicGroup(group,"G2","IT",3))); assertEquals("G2",groups.getGroup(group).name);
        groups.assign(student,group); assertEquals(1,groups.getMembers(group).size()); assertEquals(0,groups.deleteEmptyGroup(group));
        assertTrue(academic.saveSubject(new Subject(0,"CS1","First",3,"T1",teacher,null))); long subject=academic.getSubjects().get(0).id;
        assertTrue(academic.saveSubject(new Subject(subject,"CS1","Changed",4,"T1",teacher,null))); assertEquals("Changed",academic.getSubject(subject).name);
        academic.enroll(student,subject,"T1"); rejected(()->academic.enroll(student,subject,"T1"));
        Enrollment e=academic.getStudentEnrollments(student).get(0); assertNull(GpaCalculator.calculate(academic.getStudentEnrollments(student)));
        assertTrue(academic.setGrade(e.id,70)); assertEquals(2.33,GpaCalculator.calculate(academic.getStudentEnrollments(student)),0.0001);
        assertTrue(academic.setGrade(e.id,95)); assertEquals(4.0,GpaCalculator.calculate(academic.getStudentEnrollments(student)),0.0001);
        AcademicService service=new AcademicService(helper);
        assertEquals(4.0,service.studentResult(student).getGpa(),0.0001);
        assertEquals(1,service.groupResults(group).size());
        assertEquals(4.0,service.groupResults(group).get(0).getGpa(),0.0001);
        rejected(()->academic.setGrade(e.id,101)); assertEquals(Integer.valueOf(95),academic.getStudentEnrollments(student).get(0).grade);
        rejected(()->academic.deleteSubject(subject)); rejected(()->teachers.delete(teacher)); rejected(()->helper.delete(student));
        helper.getWritableDatabase().delete("enrollments","id=?",new String[]{String.valueOf(e.id)});
        assertTrue(academic.deleteSubject(subject)); groups.assign(student,null); assertEquals(1,groups.deleteEmptyGroup(group)); assertTrue(helper.delete(student)); assertTrue(teachers.delete(teacher)); helper.close();
    }
    @Test public void scheduleCrudAndIndependentConflicts() {
        TeacherDatabase ts=new TeacherDatabase(helper); GroupDatabase gs=new GroupDatabase(helper); AcademicDatabase as=new AcademicDatabase(helper); ScheduleDatabase sd=new ScheduleDatabase(helper);
        ts.save(new Teacher(0,"A","One","a@example.test","IT")); ts.save(new Teacher(0,"B","Two","b@example.test","IT")); long t1=ts.getAllTeachers().get(0).id,t2=ts.getAllTeachers().get(1).id;
        gs.save(new AcademicGroup(0,"G1","IT",1));gs.save(new AcademicGroup(0,"G2","IT",1));long g1=gs.getAllGroups().get(0).id,g2=gs.getAllGroups().get(1).id;
        as.saveSubject(new Subject(0,"C1","S",3,"T",t1,null));long s=as.getSubjects().get(0).id;
        sd.save(new Lesson(0,s,g1,t1,1,600,650,"T","A","","","",false)); long id=sd.list(null,null).get(0).id;
        rejected(()->sd.save(new Lesson(0,s,g1,t2,1,610,640,"T","B","","","",false)));
        rejected(()->sd.save(new Lesson(0,s,g2,t1,1,610,640,"T","B","","","",false)));
        rejected(()->sd.save(new Lesson(0,s,g2,t2,1,610,640,"T","a","","","",false)));
        rejected(()->sd.save(new Lesson(0,s,g2,t2,1,700,690,"T","B","","","",false)));
        sd.save(new Lesson(0,s,g2,t2,1,650,700,"T","A","","","",false));
        assertEquals(2,sd.list(null,null).size()); assertEquals(1,sd.list(g1,null).size()); assertEquals(1,sd.list(null,t1).size());
        sd.save(new Lesson(id,s,g1,t1,2,600,650,"T","C","","","",true)); assertEquals(2,sd.list(g1,null).get(0).weekday); assertTrue(sd.list(g1,null).get(0).sample);
        assertTrue(sd.delete(id)); assertEquals(1,sd.list(null,null).size()); helper.close();
    }
    @Test public void uniqueAndNumericConstraints() {
        TeacherDatabase ts=new TeacherDatabase(helper);GroupDatabase gs=new GroupDatabase(helper);AcademicDatabase as=new AcademicDatabase(helper);
        ts.save(new Teacher(0,"A","T","a@example.test","IT"));long teacher=ts.getAllTeachers().get(0).id;
        gs.save(new AcademicGroup(0,"G1","IT",1));rejected(()->gs.save(new AcademicGroup(0,"g1","IT",1)));
        rejected(()->gs.save(new AcademicGroup(0,"G2","IT",7)));
        as.saveSubject(new Subject(0,"CS","S",3,"T",teacher,null));rejected(()->as.saveSubject(new Subject(0,"cs","Other",3,"T",teacher,null)));
        rejected(()->as.saveSubject(new Subject(0,"C2","S",0,"T",teacher,null)));
        rejected(()->helper.save(new Student(0,"A","B","a@example.test","IT",0)));helper.close();
    }
    @Test public void studentAndTeacherFormValidation() {
        for (Class<? extends Activity> cls : new Class[]{StudentFormActivity.class,TeacherFormActivity.class}) {
            Intent intent=new Intent(context,cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            Activity activity=InstrumentationRegistry.getInstrumentation().startActivitySync(intent);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->activity.findViewById(R.id.save).performClick());
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertNotNull(((EditText)activity.findViewById(R.id.first_name)).getError());
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                ((EditText)activity.findViewById(R.id.first_name)).setText("Test");
                ((EditText)activity.findViewById(R.id.last_name)).setText("Person");
                ((EditText)activity.findViewById(R.id.email)).setText("invalid-email");
                if(cls==StudentFormActivity.class){((EditText)activity.findViewById(R.id.major)).setText("IT");((EditText)activity.findViewById(R.id.course)).setText("9");}
                else ((EditText)activity.findViewById(R.id.department)).setText("IT");
                activity.findViewById(R.id.save).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();assertNotNull(((EditText)activity.findViewById(R.id.email)).getError());
            if(cls==StudentFormActivity.class) assertNotNull(((EditText)activity.findViewById(R.id.course)).getError());
            activity.finish();
        }
    }
}
