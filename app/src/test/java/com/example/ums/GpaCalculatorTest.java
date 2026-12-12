package com.example.ums;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;

public class GpaCalculatorTest {
    private Enrollment row(int credits, Integer grade) {
        return new Enrollment(1, 1, 1, "student", "subject", credits, "term", grade);
    }

    @Test public void boundariesMatchDocumentedScale() {
        int[] grades = {0, 49, 50, 54, 55, 59, 60, 64, 65, 69, 70, 74, 75, 79, 80, 84, 85, 89, 90, 94, 95, 100};
        double[] expected = {0, 0, 1, 1, 1.33, 1.33, 1.67, 1.67, 2, 2, 2.33, 2.33, 2.67, 2.67, 3, 3, 3.33, 3.33, 3.67, 3.67, 4, 4};
        for (int i = 0; i < grades.length; i++) assertEquals(expected[i], GpaCalculator.points(grades[i]), 0.00001);
    }

    @Test public void weightedAndUngradedAndZero() {
        assertNull(GpaCalculator.calculate(Collections.singletonList(row(4, null))));
        assertEquals(0.0, GpaCalculator.calculate(Collections.singletonList(row(2, 0))), 0.00001);
        assertEquals(2.125, GpaCalculator.calculate(Arrays.asList(row(3, 100), row(5, 50), row(100, null))), 0.00001);
    }

    @Test(expected = IllegalArgumentException.class) public void rejectInvalidGrade() { GpaCalculator.points(101); }
}
