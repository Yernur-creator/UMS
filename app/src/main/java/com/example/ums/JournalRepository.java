package com.example.ums;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Enforces student identity, teacher assignment and schedule-day constraints at every operation. */
final class JournalRepository {
    private final StudentDatabase helper;
    JournalRepository(StudentDatabase helper){this.helper=helper;}
    static final class Row {
        final long studentId; final String firstName, lastName, name; final Integer grade;
        Row(long id,String first,String last,Integer grade){studentId=id;firstName=first;lastName=last;name=first+" "+last;this.grade=grade;}
    }
    List<Lesson> lessons(){
        if(Session.role()==RolePolicy.Role.ADMIN) return new ScheduleDatabase(helper).list(null,null);
        if(Session.role()==RolePolicy.Role.TEACHER && Session.teacherId()>0) return new ScheduleDatabase(helper).list(null,Session.teacherId());
        throw new SecurityException("Journal restricted");
    }
    private void validateLesson(SQLiteDatabase db,long lessonId,String date){
        RolePolicy.Role role=Session.role();
        if(role!=RolePolicy.Role.ADMIN && (role!=RolePolicy.Role.TEACHER || Session.teacherId()<=0)) throw new SecurityException("Journal restricted");
        SimpleDateFormat format=new SimpleDateFormat("yyyy-MM-dd",Locale.US);format.setLenient(false);Calendar day=Calendar.getInstance();
        try { if(date==null || date.length()!=10) throw new ParseException("date",0); day.setTime(format.parse(date)); if(!format.format(day.getTime()).equals(date)) throw new ParseException("date",0); }
        catch(ParseException e){throw new IllegalArgumentException("Күн дұрыс емес");}
        try(Cursor c=db.rawQuery("SELECT l.weekday,o.teacher_id FROM lessons l JOIN offerings o ON o.id=l.offering_id WHERE l.id=?",new String[]{String.valueOf(lessonId)})){
            if(!c.moveToFirst() || (role==RolePolicy.Role.TEACHER && c.getLong(1)!=Session.teacherId())) throw new SecurityException("Lesson restricted");
            int weekday=((day.get(Calendar.DAY_OF_WEEK)+5)%7)+1;
            if(c.getInt(0)!=weekday)throw new IllegalArgumentException("Таңдалған күн сабақтың апта күніне сәйкес емес");
        }
    }
    List<Row> roster(long lessonId,String date){
        SQLiteDatabase db=helper.getReadableDatabase();validateLesson(db,lessonId,date);List<Row> rows=new ArrayList<>();
        String sql="SELECT s.id,s.first_name,s.last_name,d.grade FROM lessons l JOIN offerings o ON o.id=l.offering_id JOIN group_members m ON m.group_id=o.group_id JOIN students s ON s.id=m.student_id JOIN enrollments e ON e.student_id=s.id AND e.subject_id=o.subject_id AND e.semester=o.semester COLLATE NOCASE LEFT JOIN daily_grades d ON d.lesson_id=l.id AND d.student_id=s.id AND d.lesson_date=? WHERE l.id=? ORDER BY s.last_name,s.first_name";
        try(Cursor c=db.rawQuery(sql,new String[]{date,String.valueOf(lessonId)})){while(c.moveToNext())rows.add(new Row(c.getLong(0),c.getString(1),c.getString(2),c.isNull(3)?null:c.getInt(3)));}
        java.text.Collator collator=java.text.Collator.getInstance(new Locale("kk","KZ"));collator.setStrength(java.text.Collator.PRIMARY);
        rows.sort((a,b)->{int order=collator.compare(a.lastName,b.lastName);if(order==0)order=collator.compare(a.firstName,b.firstName);return order==0?Long.compare(a.studentId,b.studentId):order;});return rows;
    }
    void save(long lessonId,long studentId,String date,int grade){
        if(grade<0||grade>100)throw new IllegalArgumentException("Баға 0–100 аралығында болуы керек");
        SQLiteDatabase db=helper.getWritableDatabase();db.beginTransaction();try{
            validateLesson(db,lessonId,date);boolean allowed=false;for(Row row:roster(lessonId,date))if(row.studentId==studentId){allowed=true;break;}
            if(!allowed)throw new SecurityException("Student not enrolled in this lesson");
            ContentValues v=new ContentValues();v.put("lesson_id",lessonId);v.put("student_id",studentId);v.put("lesson_date",date);v.put("grade",grade);
            db.insertWithOnConflict("daily_grades",null,v,SQLiteDatabase.CONFLICT_REPLACE);db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static final class DailyGrade {
        final String date; final int grade;
        DailyGrade(String date,int grade){this.date=date;this.grade=grade;}
    }
    List<DailyGrade> studentSubjectGrades(long studentId,long subjectId){
        if(!Session.canAccessStudent(studentId))throw new SecurityException("Other student restricted");
        try(Cursor c=helper.getReadableDatabase().rawQuery("SELECT 1 FROM enrollments WHERE student_id=? AND subject_id=? LIMIT 1",new String[]{String.valueOf(studentId),String.valueOf(subjectId)})){if(!c.moveToFirst())throw new SecurityException("Subject restricted");}
        List<DailyGrade> result=new ArrayList<>();
        String sql="SELECT d.lesson_date,d.grade FROM daily_grades d JOIN lessons l ON l.id=d.lesson_id JOIN offerings o ON o.id=l.offering_id JOIN group_members m ON m.student_id=d.student_id AND m.group_id=o.group_id WHERE d.student_id=? AND o.subject_id=? ORDER BY d.lesson_date DESC,l.start_min,l.id";
        try(Cursor c=helper.getReadableDatabase().rawQuery(sql,new String[]{String.valueOf(studentId),String.valueOf(subjectId)})){while(c.moveToNext())result.add(new DailyGrade(c.getString(0),c.getInt(1)));}return result;
    }
    List<String> studentGrades(long studentId){
        if(!Session.canAccessStudent(studentId))throw new SecurityException("Other student restricted");
        List<String> rows=new ArrayList<>();String sql="SELECT s.name,d.lesson_date,d.grade FROM daily_grades d JOIN lessons l ON l.id=d.lesson_id JOIN offerings o ON o.id=l.offering_id JOIN subjects s ON s.id=o.subject_id JOIN group_members m ON m.student_id=d.student_id AND m.group_id=o.group_id WHERE d.student_id=? ORDER BY d.lesson_date DESC,s.name";
        try(Cursor c=helper.getReadableDatabase().rawQuery(sql,new String[]{String.valueOf(studentId)})){while(c.moveToNext())rows.add(c.getString(0)+" · "+c.getString(1)+" · "+c.getInt(2)+" / 100");}return rows;
    }
}
