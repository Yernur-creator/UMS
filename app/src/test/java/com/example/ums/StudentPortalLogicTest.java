package com.example.ums;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.Collections;
public class StudentPortalLogicTest {
 private Lesson item(long id,int day,int start){return new Lesson(id,1,1,1,day,start,start+50,"T","A","S","G","T",true);}
 @Test public void studentCannotManageOrGrade(){RolePolicy p=new RolePolicy(RolePolicy.Role.STUDENT);assertTrue(p.allows(RolePolicy.Action.VIEW));assertFalse(p.allows(RolePolicy.Action.MANAGE));assertFalse(p.allows(RolePolicy.Action.GRADE));}
 @Test public void sessionRestrictsIdentityAndLogout(){Session.loginStudent(2);assertTrue(Session.canAccessStudent(2));assertFalse(Session.canAccessStudent(3));Session.logout();assertFalse(Session.canAccessStudent(2));}
 @Test public void nearestUsesSameDayAndWrapsWeek(){Lesson monday=item(1,1,800),friday=item(2,5,600);assertSame(monday,NextLesson.find(Arrays.asList(friday,monday),1,750));assertSame(friday,NextLesson.find(Arrays.asList(friday,monday),1,900));assertSame(monday,NextLesson.find(Arrays.asList(friday,monday),6,500));}
 @Test public void emptyScheduleHasNoNextLesson(){assertNull(NextLesson.find(Collections.emptyList(),1,600));}
}
