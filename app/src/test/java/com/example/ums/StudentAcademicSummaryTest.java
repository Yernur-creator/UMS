package com.example.ums;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class StudentAcademicSummaryTest {
    @Test public void totalsExcludeUngradedOnlyWhenRequested() {
        Enrollment a=new Enrollment  (1,1,1,"S","A",3,"Күз",90);
        Enrollment b=new Enrollment  (2,1,2,"S","B",4,"Көктем",null);
        assertEquals(7,StudentAcademicSummary.credits(Arrays.asList(a,b),false));
        assertEquals(3,StudentAcademicSummary.credits(Arrays.asList(a,b),true));
    }
    @Test public void groupsRealSemestersWithoutInventingCourse() {
        Enrollment a=new Enrollment(1,1,1,"S","A",3,"Күз",90);
        Enrollment b=new Enrollment(2,1,1,"S","A",3,"Күз",80);
        Enrollment c=new Enrollment(3,1,2,"S","B",4,"",null);
        assertEquals(2,StudentAcademicSummary.bySemester(Arrays.asList(a,b,c)).get("Күз").size());
        assertEquals(1,StudentAcademicSummary.bySemester(Arrays.asList(a,b,c)).get("Семестр көрсетілмеген").size());
        assertTrue(StudentAcademicSummary.bySemester(Collections.emptyList()).isEmpty());
    }
}
