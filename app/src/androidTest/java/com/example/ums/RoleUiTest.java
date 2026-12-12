package com.example.ums;

import static org.junit.Assert.*;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class RoleUiTest {
    private android.view.accessibility.AccessibilityNodeInfo findNode(android.view.accessibility.AccessibilityNodeInfo node,String cls,String text) {
        if(node==null)return null;
        if(cls.contentEquals(node.getClassName()) && (text==null || text.contentEquals(node.getText())))return node;
        for(int i=0;i<node.getChildCount();i++){android.view.accessibility.AccessibilityNodeInfo found=findNode(node.getChild(i),cls,text);if(found!=null)return found;}
        return null;
    }
    private void check(RolePolicy.Role role, Class<? extends Activity> screen, int id, int visibility) {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        Assume.assumeTrue("Requires isolatedcheck application ID",context.getPackageName().equals("com.example.ums.isolatedcheck"));
        Session.login(role);
        Activity a=InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(context,screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        assertEquals(screen.getSimpleName(),visibility,a.findViewById(id).getVisibility());
        InstrumentationRegistry.getInstrumentation().runOnMainSync(a::finish);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }
    @Test public void teacherCannotSeeManagementButtons() {
        check(RolePolicy.Role.TEACHER,StudentsActivity.class,R.id.add_student,View.GONE);
        check(RolePolicy.Role.TEACHER,TeachersActivity.class,R.id.add_teacher,View.GONE);
        check(RolePolicy.Role.TEACHER,GroupsActivity.class,R.id.add_group,View.GONE);
        check(RolePolicy.Role.TEACHER,SubjectsActivity.class,R.id.add_subject,View.GONE);
        check(RolePolicy.Role.TEACHER,ScheduleActivity.class,R.id.add_lesson,View.GONE);
        check(RolePolicy.Role.TEACHER,MainActivity.class,R.id.load_samples,View.GONE);
    }
    @Test public void teacherCanEditGradeButCannotEnroll() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        Assume.assumeTrue("Requires isolatedcheck application ID",context.getPackageName().equals("com.example.ums.isolatedcheck"));
        StudentDatabase db=new StudentDatabase(context); String unique=java.util.UUID.randomUUID().toString();
        db.save(new Student(0,"Test","Grade","grade-"+unique+"@example.invalid","IT",1));
        long student=0; for(Student s:db.getAllStudents()) if(s.getEmail().equals("grade-"+unique+"@example.invalid")) student=s.id;
        assertTrue(student>0);
        TeacherDatabase teachers=new TeacherDatabase(db); teachers.save(new Teacher(0,"Test","Grade","teacher-"+unique+"@example.invalid","IT"));
        long teacher=0;for(Teacher t:teachers.getAllTeachers()) if(t.getEmail().equals("teacher-"+unique+"@example.invalid")) teacher=t.id;
        AcademicDatabase academic=new AcademicDatabase(db); academic.saveSubject(new Subject(0,"TEST-"+unique,"Test",3,"Test",teacher,null));
        long subject=0;for(Subject s:academic.getSubjects()) if(s.code.equals("TEST-"+unique)) subject=s.id;
        academic.enroll(student,subject,"Test"); long enrollment=academic.getStudentEnrollments(student).get(0).id;
        Session.login(RolePolicy.Role.TEACHER);
        Intent intent=new Intent(context,AcademicResultActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(AcademicResultActivity.EXTRA_STUDENT_ID,student);
        Activity activity=InstrumentationRegistry.getInstrumentation().startActivitySync(intent);
        for(int i=0;i<50 && ((android.widget.ListView) activity.findViewById(R.id.enrollment_list)).getAdapter().getCount()==0;i++) Thread.sleep(100);
        assertEquals(View.GONE,activity.findViewById(R.id.enroll).getVisibility());
        android.widget.ListView list=activity.findViewById(R.id.enrollment_list);
        assertEquals(1,list.getAdapter().getCount());
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->list.performItemClick(list.getChildAt(0),0,list.getAdapter().getItemId(0)));
        android.app.UiAutomation ui=InstrumentationRegistry.getInstrumentation().getUiAutomation();
        android.view.accessibility.AccessibilityNodeInfo input=null;
        for(int i=0;i<30 && input==null;i++){Thread.sleep(100);input=findNode(ui.getRootInActiveWindow(),"android.widget.EditText",null);}
        assertNotNull(input); android.os.Bundle text=new android.os.Bundle();
        text.putCharSequence(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,"85");
        assertTrue(input.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT,text));
        android.view.accessibility.AccessibilityNodeInfo save=findNode(ui.getRootInActiveWindow(),"android.widget.Button",context.getString(R.string.save));
        assertNotNull(save);assertTrue(save.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK));
        for(int i=0;i<50 && academic.getStudentEnrollments(student).get(0).grade==null;i++) Thread.sleep(100);
        assertEquals(Integer.valueOf(85),academic.getStudentEnrollments(student).get(0).grade);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(activity::finish); db.close();
    }
    @Test public void adminCanSeeManagementButtons() {
        check(RolePolicy.Role.ADMIN,StudentsActivity.class,R.id.add_student,View.VISIBLE);
        check(RolePolicy.Role.ADMIN,TeachersActivity.class,R.id.add_teacher,View.VISIBLE);
        check(RolePolicy.Role.ADMIN,GroupsActivity.class,R.id.add_group,View.VISIBLE);
        check(RolePolicy.Role.ADMIN,SubjectsActivity.class,R.id.add_subject,View.VISIBLE);
        check(RolePolicy.Role.ADMIN,ScheduleActivity.class,R.id.add_lesson,View.VISIBLE);
        check(RolePolicy.Role.ADMIN,MainActivity.class,R.id.load_samples,View.VISIBLE);
    }
}
