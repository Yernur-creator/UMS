package com.example.ums;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Summaries of actual enrollments; repeated enrollments remain separate. */
final class StudentAcademicSummary {
    private StudentAcademicSummary() { }
    static int credits(List<Enrollment> entries, boolean gradedOnly) {
        int total=0;
        for (Enrollment e:entries) if (!gradedOnly || e.grade!=null) total+=e.credits;
        return total;
    }
    static Map<String,List<Enrollment>> bySemester(List<Enrollment> entries) {
        Map<String,List<Enrollment>> groups=new LinkedHashMap<>();
        for (Enrollment e:entries) {
            String term=e.semester==null || e.semester.trim().isEmpty()?"Семестр көрсетілмеген":e.semester;
            if (!groups.containsKey(term)) groups.put(term,new ArrayList<>());
            groups.get(term).add(e);
        }
        return groups;
    }
}
