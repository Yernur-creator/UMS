package com.example.ums;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;
public class ScheduleRowsTest {
    private Lesson lesson(long id,int day) { return new Lesson(id,1,1,1,day,780,830,"T","A","Long subject","G","T",true); }
    @Test public void emptySelectionHasNoDayRows() { assertTrue(ScheduleRows.from(Collections.emptyList()).isEmpty()); }
    @Test public void headersAndCardsKeepLessonIdentity() {
        Lesson monday=lesson(3,1), friday=lesson(7,5);
        List<ScheduleRows.Row> rows=ScheduleRows.from(Arrays.asList(monday,friday));
        assertEquals(9,rows.size()); assertEquals(1,rows.get(0).day); assertSame(monday,rows.get(1).lesson);
        assertTrue(rows.get(2).emptyDay); assertEquals(5,rows.get(5).day); assertSame(friday,rows.get(6).lesson);
    }
}
