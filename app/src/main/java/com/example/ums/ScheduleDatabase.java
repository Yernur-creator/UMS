package com.example.ums;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.List;

public final class ScheduleDatabase {
    private final StudentDatabase helper;
    public ScheduleDatabase(Context context) { this(new StudentDatabase(context)); }
    ScheduleDatabase(StudentDatabase helper) { this.helper=helper; }

    public List<Lesson> list(Long groupId, Long teacherId) {
        if(Session.role()==RolePolicy.Role.STUDENT) {
            Long own=null;
            try(Cursor c=helper.getReadableDatabase().rawQuery("SELECT group_id FROM group_members WHERE student_id=?",new String[]{String.valueOf(Session.studentId())})) { if(c.moveToFirst()) own=c.getLong(0); }
            if(own==null || groupId==null || !own.equals(groupId) || teacherId!=null) throw new SecurityException("Schedule restricted");
        }
        if(Session.role()==RolePolicy.Role.TEACHER) { if(Session.teacherId()<=0 || (teacherId!=null && teacherId!=Session.teacherId())) throw new SecurityException("Schedule restricted"); teacherId=Session.teacherId(); }
        List<Lesson> result = new ArrayList<>();
        String sql="SELECT l.*, o.subject_id,o.group_id,o.teacher_id,o.semester,s.name AS subject_name,"
                + "g.name AS group_name,t.first_name || ' ' || t.last_name AS teacher_name "
                + "FROM lessons l JOIN offerings o ON o.id=l.offering_id JOIN subjects s ON s.id=o.subject_id "
                + "JOIN academic_groups g ON g.id=o.group_id JOIN teachers t ON t.id=o.teacher_id "
                + "WHERE (?='0' OR o.group_id=?) AND (?='0' OR o.teacher_id=?) "
                + "ORDER BY l.weekday,l.start_min,l.id";
        String g=groupId==null?"0":String.valueOf(groupId), t=teacherId==null?"0":String.valueOf(teacherId);
        try (Cursor c=helper.getReadableDatabase().rawQuery(sql,new String[]{g,g,t,t})) {
            while(c.moveToNext()) result.add(new Lesson(c.getLong(c.getColumnIndexOrThrow("id")),
                    c.getLong(c.getColumnIndexOrThrow("subject_id")),c.getLong(c.getColumnIndexOrThrow("group_id")),
                    c.getLong(c.getColumnIndexOrThrow("teacher_id")),c.getInt(c.getColumnIndexOrThrow("weekday")),
                    c.getInt(c.getColumnIndexOrThrow("start_min")),c.getInt(c.getColumnIndexOrThrow("end_min")),
                    c.getString(c.getColumnIndexOrThrow("semester")),c.getString(c.getColumnIndexOrThrow("room")),
                    c.getString(c.getColumnIndexOrThrow("subject_name")),c.getString(c.getColumnIndexOrThrow("group_name")),
                    c.getString(c.getColumnIndexOrThrow("teacher_name")),c.getInt(c.getColumnIndexOrThrow("is_sample"))==1));
        }
        return result;
    }

    public void save(Lesson lesson) {
        if(!Session.canManage()) throw new SecurityException("Schedule changes restricted");
        SQLiteDatabase db=helper.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues o=new ContentValues(); o.put("subject_id",lesson.subjectId); o.put("group_id",lesson.groupId);
            o.put("teacher_id",lesson.teacherId); o.put("semester",lesson.semester);
            db.insertWithOnConflict("offerings",null,o,SQLiteDatabase.CONFLICT_IGNORE);
            long offering;
            try(Cursor c=db.rawQuery("SELECT id FROM offerings WHERE subject_id=? AND group_id=? AND teacher_id=? AND semester=?",
                    new String[]{String.valueOf(lesson.subjectId),String.valueOf(lesson.groupId),String.valueOf(lesson.teacherId),lesson.semester})) {
                if (!c.moveToFirst()) throw new IllegalStateException("Offering unavailable");
                offering=c.getLong(0);
            }
            ContentValues v=new ContentValues();v.put("offering_id",offering);v.put("weekday",lesson.weekday);
            v.put("start_min",lesson.start);v.put("end_min",lesson.end);v.put("room",lesson.room);
            v.put("is_sample",lesson.sample?1:0);
            if(lesson.id==0) db.insertOrThrow("lessons",null,v);
            else if(db.update("lessons",v,"id=?",new String[]{String.valueOf(lesson.id)})!=1)
                throw new IllegalStateException("Lesson unavailable");
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public boolean delete(long id) {
        if(!Session.canManage()) throw new SecurityException("Schedule changes restricted");
        return helper.getWritableDatabase().delete("lessons","id=?",new String[]{String.valueOf(id)})==1;
    }

    public void close() { helper.close(); }
}
