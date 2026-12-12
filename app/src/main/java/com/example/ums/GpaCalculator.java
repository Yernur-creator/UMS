package com.example.ums;

import java.util.List;

public final class GpaCalculator {
    private GpaCalculator() { }
    // Project sample scale; change these thresholds when the university provides its policy.
    public static double points(int grade) {
        if (grade < 0 || grade > 100) throw new IllegalArgumentException("Grade outside 0–100");
        if (grade >= 95) return 4.0;
        if (grade >= 90) return 3.67;
        if (grade >= 85) return 3.33;
        if (grade >= 80) return 3.0;
        if (grade >= 75) return 2.67;
        if (grade >= 70) return 2.33;
        if (grade >= 65) return 2.0;
        if (grade >= 60) return 1.67;
        if (grade >= 55) return 1.33;
        if (grade >= 50) return 1.0;
        return 0.0;
    }
    // Every graded enrollment counts, including retakes; ungraded entries are excluded.
    public static Double calculate(List<Enrollment> enrollments) {
        double weighted = 0;
        long credits = 0;
        for (Enrollment e : enrollments) {
            if (e.grade != null) {
                weighted += points(e.grade) * e.credits;
                credits += e.credits;
            }
        }
        return credits == 0 ? null : weighted / credits;
    }
}
