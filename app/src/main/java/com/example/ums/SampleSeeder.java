package com.example.ums;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.List;

/** Explicit, atomic, repeatable sample import. It never updates existing grades or people. */
public final class SampleSeeder {
    private static final String TERM = "Үлгі семестр";
    private static final String[] GROUPS = {"3ПО-624","3ПО-424","3ПО-224"};
    static final String[] FIRST = {"Айдана","Аружан","Данияр","Әлихан","Айсұлу","Ерасыл","Мадина","Нұрасыл","Әсел","Мирас","Алина","Арман","Дильназ","Нұрәлі","Інжу","Санжар","Томирис","Рамазан","Кәусар","Әмір"};
    static final String[] LAST = {"Ахметова","Беков","Серік","Нұрланова","Ермеков","Асанова","Жақыпов","Төлеген","Омарова","Қасымов","Мұратова","Сағындық","Баймұрат","Әбдірахман","Қуатова","Тілеуберді","Иманова","Кенжебек","Есенова","Жұмабек"};
    private static final String[] SUBJECTS = {"Мәдениеттану","Құқық негіздері","Философия негіздері",
            "Әлеуметтану және саясаттану","Дене тәрбиесі","Java-да бағдарламалау",
            "Алгоритмдеу және бағдарламалау","Объектіге бағытталған бағдарламалау",
            "Бағдарламалық қамтамасыз етуді жобалау және әзірлеу",
            "Бағдарламалық қамтамасыз етудің дизайнын және прототипін әзірлеу"};
    // day, pair (4–7), subject index. Days on 424/624 are inferred from row order.
    private static final int[][][] SLOTS = {
        {{1,5,8},{1,6,7},{1,7,6},{2,4,1},{2,5,8},{2,6,9},{2,7,4},{3,4,2},{3,5,6},{3,6,5},{3,7,4},{4,4,6},{4,5,7},{4,6,9},{4,7,5},{5,5,3},{5,6,8},{5,7,9}},
        {{1,5,0},{1,6,4},{1,7,5},{2,4,8},{2,5,1},{2,6,2},{2,7,9},{3,5,4},{3,6,3},{3,7,5},{4,4,8},{4,5,6},{4,6,7},{4,7,9},{5,4,6},{5,5,7},{5,6,9},{5,7,6}},
        {{1,4,0},{1,5,1},{1,6,9},{1,7,4},{2,5,2},{2,6,8},{2,7,5},{3,4,6},{3,5,9},{3,6,4},{4,4,8},{4,5,9},{4,6,6},{4,7,7},{5,4,3},{5,5,6},{5,6,7},{5,7,5}}
    };
    static final String[] SURNAMES={"Кенжетаева","Батырбек","Талайбекқызы","Алайдарова","Тоилыбаева","Мұхаммадин","Нәсір","Ергеш","Сәрсенова"};
    static final String[] INITIALS={"С.А.","Ғ.Р.","А.","М.","С.Д.","А.","А.","З.","Аяулым"};
    public static final class Result {
        public int lessons, skipped;
        public final List<String> skippedDetails = new ArrayList<>();
    }
    private final StudentDatabase helper;
    public SampleSeeder(StudentDatabase helper) { this.helper=helper; }

    public Result run() {
        SQLiteDatabase db=helper.getWritableDatabase();
        Result result=new Result();
        db.beginTransaction();
        try {
            long[] teacher=new long[SURNAMES.length];
            for(int i=0;i<teacher.length;i++) teacher[i]=teacher(db,i);
            long[] subjects=new long[SUBJECTS.length];
            for(int i=0;i<subjects.length;i++) subjects[i]=subject(db,i,teacher[teacherFor(0,i)]);
            for(int g=0;g<GROUPS.length;g++) {
                long group=group(db,g);
                List<Long> students=students(db,group,g);
                for(int s=0;s<SUBJECTS.length;s++) {
                    if(g==0 && s==0) continue; // Culture is not visible for 3ПО-624.
                    int teacherIndex=teacherFor(g,s);
                    long lecturer=teacherIndex==8 ? unknownTeacher(db,g,s) : teacher[teacherIndex];
                    offering(db,subjects[s],group,lecturer);
                    for(int n=0;n<students.size();n++) {
                        ContentValues v=new ContentValues();
                        v.put("student_id",students.get(n)); v.put("subject_id",subjects[s]); v.put("semester",TERM);
                        v.put("grade",70+((g*11+n*7+s*3)%26));
                        db.insertWithOnConflict("enrollments",null,v,SQLiteDatabase.CONFLICT_IGNORE);
                    }
                }
                for(int[] slot:SLOTS[g]) {
                    int s=slot[2], teacherIndex=teacherFor(g,s);
                    long lecturer=teacherIndex==8 ? unknownTeacher(db,g,s) : teacher[teacherIndex];
                    long offering=offering(db,subjects[s],group,lecturer);
                    if(ensureLesson(db,g,slot[0],slot[1],offering,group,lecturer)) result.lessons++;
                    else {
                        result.skipped++;
                        result.skippedDetails.add(GROUPS[g]+" · "+dayName(slot[0])+" · "+slot[1]+"-жұп · "+SUBJECTS[s]);
                    }
                }
            }
            AuthRepository.bindDemoStudent(db);
            AuthRepository.bindDemoTeacher(db);
            AuthRepository.syncPersonalAccounts(db);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        return result;
    }

    private static String dayName(int day) {
        return new String[]{"Дүйсенбі","Сейсенбі","Сәрсенбі","Бейсенбі","Жұма"}[day-1];
    }

    private int teacherFor(int group,int subject) {
        switch(subject) {
            case 0: case 2: return 0;
            case 1: return 1;
            case 3: return group==0 ? 0 : 8;
            case 4: return group==1 ? 8 : 7;
            case 5: return group==1 ? 6 : 8;
            case 6: return 2;
            case 7: return group==0 ? 5 : 3;
            case 8: return 3;
            default: return 4;
        }
    }

    private long teacher(SQLiteDatabase db,int i) {
        String key="teacher:"+i;
        long existing=SampleIdentity.linked(db,"teacher",key);
        if(existing>0) return existing;
        if(find(db,"SELECT id FROM teachers WHERE email=? LIMIT 1",new String[]{"sample-teacher-"+i+"@ums.invalid"})>0)
            throw new IllegalStateException("Unverified legacy sample teacher");
        existing=find(db,"SELECT id FROM teachers WHERE last_name=? AND first_name=? LIMIT 1",
                new String[]{SURNAMES[i],INITIALS[i]});
        if(existing>0) return existing;
        ContentValues v=new ContentValues(); v.put("first_name",INITIALS[i]);v.put("last_name",SURNAMES[i]);
        v.put("email",SampleIdentity.uniqueEmail(db,INITIALS[i],SURNAMES[i],"teacher",0));v.put("department","Үлгі дерек");
        long id=db.insertOrThrow("teachers",null,v);SampleIdentity.link(db,"teacher",key,id);return id;
    }

    private long unknownTeacher(SQLiteDatabase db,int group,int subject) {
        String key="unknown:"+group+":"+subject;
        long existing=SampleIdentity.linked(db,"teacher",key);
        if(existing>0)return existing;
        if(find(db,"SELECT id FROM teachers WHERE email=? LIMIT 1",new String[]{"sample-unknown-"+group+"-"+subject+"@ums.invalid"})>0)
            throw new IllegalStateException("Unverified legacy sample teacher");
        int pos=SampleIdentity.unknownIndex(group,subject);
        if(pos<0)throw new IllegalStateException("Unknown sample teacher mapping");
        String first=SampleIdentity.FAKE_FIRST[pos],last=SampleIdentity.FAKE_LAST[pos];
        ContentValues v=new ContentValues();v.put("first_name",first);v.put("last_name",last);
        v.put("email",SampleIdentity.uniqueEmail(db,first,last,"teacher",0));v.put("department","Үлгі дерек");
        long id=db.insertOrThrow("teachers",null,v);SampleIdentity.link(db,"teacher",key,id);return id;
    }

    private long subject(SQLiteDatabase db,int i,long teacher) {
        String code=String.format(java.util.Locale.US,"UMS-SAMPLE-%02d",i+1);
        long existing=find(db,"SELECT id FROM subjects WHERE code=? AND name=?",new String[]{code,SUBJECTS[i]});
        if(existing>0) return existing;
        ContentValues v=new ContentValues();v.put("code",code);v.put("name",SUBJECTS[i]);
        v.put("credits",3);v.put("semester",TERM);v.put("teacher_id",teacher);
        return db.insertOrThrow("subjects",null,v);
    }

    private long group(SQLiteDatabase db,int i) {
        long existing=find(db,"SELECT id FROM academic_groups WHERE name=?",new String[]{GROUPS[i]});
        if(existing>0) return existing;
        ContentValues v=new ContentValues();v.put("name",GROUPS[i]);v.put("program","ПО-разработчик");v.put("course",3);
        return db.insertOrThrow("academic_groups",null,v);
    }

    private List<Long> students(SQLiteDatabase db,long group,int index) {
        List<Long> members=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT student_id FROM group_members WHERE group_id=? ORDER BY student_id",
                new String[]{String.valueOf(group)})) { while(c.moveToNext()) members.add(c.getLong(0)); }
        if(members.size()>20) throw new IllegalStateException("Group has more than 20 students");
        for(int candidate=0;members.size()<20 && candidate<1000;candidate++) {
            String key=index+":"+candidate;
            if(SampleIdentity.linked(db,"student",key)>0)continue;
            if(find(db,"SELECT id FROM students WHERE email=? LIMIT 1",new String[]{"sample-g"+index+"-"+candidate+"@ums.invalid"})>0)
                throw new IllegalStateException("Unverified legacy sample student");
            String first=FIRST[candidate%FIRST.length], last=LAST[(candidate+index*3)%LAST.length];
            String email=SampleIdentity.uniqueEmail(db,first,last,"student",0);
            if(find(db,"SELECT id FROM students WHERE email=? OR (first_name=? AND last_name=?) LIMIT 1",new String[]{email,first,last})>0) continue;
            ContentValues v=new ContentValues();v.put("first_name",first);
            v.put("last_name",last);v.put("email",email);
            v.put("major","ПО-разработчик");v.put("course",3);
            long student=db.insertOrThrow("students",null,v);
            SampleIdentity.link(db,"student",key,student);
            ContentValues member=new ContentValues();member.put("student_id",student);member.put("group_id",group);
            db.insertOrThrow("group_members",null,member);
            members.add(student);
        }
        if(members.size()!=20) throw new IllegalStateException("Could not fill group");
        return members;
    }

    private long offering(SQLiteDatabase db,long subject,long group,long teacher) {
        String[] args={String.valueOf(subject),String.valueOf(group),String.valueOf(teacher),TERM};
        long id=find(db,"SELECT id FROM offerings WHERE subject_id=? AND group_id=? AND teacher_id=? AND semester=?",args);
        if(id>0)return id;
        ContentValues v=new ContentValues();v.put("subject_id",subject);v.put("group_id",group);
        v.put("teacher_id",teacher);v.put("semester",TERM);return db.insertOrThrow("offerings",null,v);
    }

    private boolean ensureLesson(SQLiteDatabase db,int groupIndex,int day,int pair,long offering,long group,long teacher) {
        String key=groupIndex+":"+day+":"+pair;
        long linked=find(db,"SELECT sl.row_id FROM sample_links sl JOIN lessons l ON l.id=sl.row_id WHERE sl.kind='lesson' AND sl.sample_key=?",new String[]{key});
        if(linked>0)return true;
        int start=780+(pair-4)*60,end=start+50;
        String room="Үлгі-"+(301+groupIndex);
        if(find(db,"SELECT l.id FROM lessons l JOIN offerings o ON o.id=l.offering_id WHERE l.weekday=? AND l.start_min<? AND ?<l.end_min AND (o.group_id=? OR o.teacher_id=? OR l.room=? COLLATE NOCASE) LIMIT 1",
                new String[]{String.valueOf(day),String.valueOf(end),String.valueOf(start),String.valueOf(group),String.valueOf(teacher),room})>0) return false;
        ContentValues v=new ContentValues();v.put("offering_id",offering);v.put("weekday",day);
        v.put("start_min",start);v.put("end_min",end);v.put("room",room);v.put("is_sample",1);
        long id=db.insertOrThrow("lessons",null,v);
        ContentValues link=new ContentValues();link.put("kind","lesson");link.put("sample_key",key);link.put("row_id",id);
        db.insertWithOnConflict("sample_links",null,link,SQLiteDatabase.CONFLICT_REPLACE);
        return true;
    }

    private long find(SQLiteDatabase db,String sql,String[] args) {
        try(Cursor c=db.rawQuery(sql,args)){return c.moveToFirst()?c.getLong(0):0;}
    }
}
