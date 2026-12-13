package com.example.ums;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Locale;

/** Sample provenance is recorded separately; no unmarked user record is renamed. */
final class SampleIdentity {
    static final String[] FAKE_FIRST={"Аяулым","Айдана","Ержан","Мадина","Данияр","Аружан"};
    static final String[] FAKE_LAST={"Сәрсенова","Нұрбекова","Төлегенов","Қасымова","Ермеков","Бекенова"};
    private static final String CYR="абвгғдеёжзийкқлмнңоөпрстуұүфхһцчшщъыьэюяіә";
    private static final String[] LAT={"a","b","v","g","g","d","e","yo","zh","z","i","y","k","k","l","m","n","n","o","o","p","r","s","t","u","u","u","f","kh","h","ts","ch","sh","shch","","y","","e","yu","ya","i","a"};
    private SampleIdentity() { }
    static void createTable(SQLiteDatabase db){db.execSQL("CREATE TABLE sample_entities (kind TEXT NOT NULL, sample_key TEXT NOT NULL, row_id INTEGER NOT NULL, PRIMARY KEY(kind,sample_key), UNIQUE(kind,row_id))");}
    static boolean isSampleEmail(String email){return email!=null && email.toLowerCase(Locale.ROOT).matches("[a-z0-9.]+\\.sample[0-9]*@ums\\.invalid");}
    static long linked(SQLiteDatabase db,String kind,String key){
        try(Cursor c=db.rawQuery("SELECT e.row_id FROM sample_entities e JOIN "+(kind.equals("teacher")?"teachers":"students")+" p ON p.id=e.row_id WHERE e.kind=? AND e.sample_key=?",new String[]{kind,key})){return c.moveToFirst()?c.getLong(0):0;}
    }
    static void link(SQLiteDatabase db,String kind,String key,long id){ContentValues v=new ContentValues();v.put("kind",kind);v.put("sample_key",key);v.put("row_id",id);db.insertOrThrow("sample_entities",null,v);}
    static String uniqueEmail(SQLiteDatabase db,String first,String last,String kind,long id){
        StringBuilder initials=new StringBuilder();
        for(String part:first.split("[.\\s]+")){String value=latin(part);if(!value.isEmpty()){if(initials.length()>0)initials.append('.');initials.append(value.charAt(0));}}
        String latinLast=latin(last);String base=(initials.length()==0?"sample":initials.toString())+"."+(latinLast.isEmpty()?"person":latinLast)+".sample";
        for(int n=1;n<10000;n++){
            String email=base+(n==1?"":String.valueOf(n))+"@ums.invalid";
            try(Cursor c=db.rawQuery("SELECT 1 FROM students WHERE email=? COLLATE NOCASE AND (?!='student' OR id!=?) UNION ALL SELECT 1 FROM teachers WHERE email=? COLLATE NOCASE AND (?!='teacher' OR id!=?) LIMIT 1",new String[]{email,kind,String.valueOf(id),email,kind,String.valueOf(id)})){if(!c.moveToFirst())return email;}
        }
        throw new IllegalStateException("No unique sample email available");
    }
    static String latin(String name){StringBuilder out=new StringBuilder();for(char ch:name.toLowerCase(Locale.ROOT).toCharArray()){int i=CYR.indexOf(ch);if(i>=0)out.append(LAT[i]);else if(ch>='a'&&ch<='z')out.append(ch);}return out.toString();}
    static void migrateLegacy(SQLiteDatabase db){
        if(exists(db,"SELECT 1 FROM academic_groups WHERE name=?",new String[]{"IT-624"}) && exists(db,"SELECT 1 FROM academic_groups WHERE name=?",new String[]{"3ПО-824"})) throw new IllegalStateException("Group 3ПО-824 already exists");
        db.execSQL("UPDATE academic_groups SET name=? WHERE name=?",new Object[]{"3ПО-824","IT-624"});
        migrateStudents(db);migrateTeachers(db);
    }
    private static boolean exists(SQLiteDatabase db,String query,String[] args){try(Cursor c=db.rawQuery(query,args)){return c.moveToFirst();}}
    private static void migrateStudents(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT s.id,s.first_name,s.last_name,s.email,s.major,s.course,g.name FROM students s LEFT JOIN group_members m ON m.student_id=s.id LEFT JOIN academic_groups g ON g.id=m.group_id WHERE s.email LIKE 'sample-g%@ums.invalid' ORDER BY s.id",null)){
            while(c.moveToNext()){
                long id=c.getLong(0);String first=c.getString(1),last=c.getString(2),email=c.getString(3),major=c.getString(4),group=c.getString(6);
                java.util.regex.Matcher m=java.util.regex.Pattern.compile("sample-g([0-2])-([0-9]+)@ums\\.invalid").matcher(email);
                if(!m.matches())continue;int g=Integer.parseInt(m.group(1));int n;try{n=Integer.parseInt(m.group(2));}catch(NumberFormatException e){continue;}
                String[] groups={"3ПО-624","3ПО-424","3ПО-224"};
                if(n>=1000 || !first.equals(SampleSeeder.FIRST[n%20]) || !last.equals(SampleSeeder.LAST[(n+g*3)%20]) || !"ПО-разработчик".equals(major) || c.getInt(5)!=3 || !groups[g].equals(group))continue;
                String key=g+":"+n;link(db,"student",key,id);ContentValues v=new ContentValues();v.put("email",uniqueEmail(db,first,last,"student",id));db.update("students",v,"id=?",new String[]{String.valueOf(id)});
            }
        }
    }
    private static void migrateTeachers(SQLiteDatabase db){
        String[] oldLast={"Кенжетаева","Батырбек","Талайбекқызы","Алайдарова","Тоныбаева","Мұхамедин","Нәсір","Ергеш","Үлгі оқытушы"};
        String[] oldFirst={"С.А.","Ғ.Р.","А.","М.","С.Д.","А.","А.","З.","анықталмаған"};
        try(Cursor c=db.rawQuery("SELECT id,first_name,last_name,email,department FROM teachers WHERE email LIKE 'sample-%@ums.invalid' ORDER BY id",null)){
            while(c.moveToNext()){
                long id=c.getLong(0);String first=c.getString(1),last=c.getString(2),email=c.getString(3),dept=c.getString(4),key=null;
                java.util.regex.Matcher normal=java.util.regex.Pattern.compile("sample-teacher-([0-8])@ums\\.invalid").matcher(email);
                java.util.regex.Matcher unknown=java.util.regex.Pattern.compile("sample-unknown-([0-2])-([0-9]+)@ums\\.invalid").matcher(email);
                if(normal.matches()){
                    int i=Integer.parseInt(normal.group(1));if(!first.equals(oldFirst[i])||!last.equals(oldLast[i])||!dept.equals("Үлгі дерек"))continue;
                    key="teacher:"+i;if(i==4)last="Тоилыбаева";if(i==5)last="Мұхаммадин";if(i==8){first=FAKE_FIRST[0];last=FAKE_LAST[0];}
                }else if(unknown.matches()){
                    int g=Integer.parseInt(unknown.group(1)),s=Integer.parseInt(unknown.group(2));int pos=unknownIndex(g,s);
                    if(pos<1 || !first.equals("Үлгі "+new String[]{"3ПО-624","3ПО-424","3ПО-224"}[g]+" / "+(s+1)) || !last.equals("Оқытушы") || !dept.equals("Үлгі — аты анықталмаған"))continue;
                    key="unknown:"+g+":"+s;first=FAKE_FIRST[pos];last=FAKE_LAST[pos];
                }else continue;
                link(db,"teacher",key,id);ContentValues v=new ContentValues();v.put("first_name",first);v.put("last_name",last);v.put("department","Үлгі дерек");v.put("email",uniqueEmail(db,first,last,"teacher",id));db.update("teachers",v,"id=?",new String[]{String.valueOf(id)});
            }
        }
    }
    static int unknownIndex(int group,int subject){if(group==0&&subject==5)return 1;if(group==1&&subject==3)return 2;if(group==1&&subject==4)return 3;if(group==2&&subject==3)return 4;if(group==2&&subject==5)return 5;return -1;}
}
