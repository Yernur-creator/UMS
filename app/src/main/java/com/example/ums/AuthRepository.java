package com.example.ums;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;

public final class AuthRepository {
    private final StudentDatabase helper;
    public AuthRepository(StudentDatabase helper) { this.helper = helper; }
    static void createAccounts(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE accounts (username TEXT PRIMARY KEY COLLATE NOCASE, role TEXT NOT NULL, salt BLOB NOT NULL, password_hash BLOB NOT NULL, iterations INTEGER NOT NULL)");
        addDemo(db, "admin", "Admin2026!", RolePolicy.Role.ADMIN);
        addDemo(db, "teacher", "Teacher2026!", RolePolicy.Role.TEACHER);
    }
    static void createStudentAccount(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE accounts ADD COLUMN student_id INTEGER REFERENCES students(id)");
        addDemo(db,"student","Student2026!",RolePolicy.Role.STUDENT);
        bindDemoStudent(db);
    }
    static void bindDemoStudent(SQLiteDatabase db) {
        db.execSQL("UPDATE accounts SET student_id=(SELECT row_id FROM sample_entities WHERE kind='student' AND sample_key='0:0') WHERE username='student' AND student_id IS NULL");
    }
    static void bindDemoTeacher(SQLiteDatabase db) {
        db.execSQL("UPDATE accounts SET teacher_id=(SELECT row_id FROM sample_entities WHERE kind='teacher' AND sample_key='teacher:3') WHERE username='teacher' AND role='TEACHER' AND teacher_id IS NULL");
    }
    public long teacherIdFor(String username) throws AuthenticationException {
        try (Cursor c=helper.getReadableDatabase().rawQuery("SELECT a.teacher_id FROM accounts a JOIN teachers t ON t.id=a.teacher_id WHERE a.username=? COLLATE NOCASE AND a.role='TEACHER'",new String[]{username.trim()})) {
            if(!c.moveToFirst()) throw new AuthenticationException(); return c.getLong(0);
        }
    }
    public long studentIdFor(String username) throws AuthenticationException {
        try (Cursor c=helper.getReadableDatabase().rawQuery("SELECT a.student_id FROM accounts a JOIN students s ON s.id=a.student_id WHERE a.username=? COLLATE NOCASE AND a.role='STUDENT'",new String[]{username.trim()})) {
            if(!c.moveToFirst()) throw new AuthenticationException(); return c.getLong(0);
        }
    }
    static void createPersonalAccounts(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE personal_accounts (role TEXT NOT NULL CHECK(role IN ('STUDENT','TEACHER')), person_id INTEGER NOT NULL, username TEXT NOT NULL COLLATE NOCASE UNIQUE REFERENCES accounts(username) ON DELETE RESTRICT, PRIMARY KEY(role,person_id))");
        syncPersonalAccounts(db);
    }
    static void syncPersonalAccounts(SQLiteDatabase db) {
        for(String role:new String[]{"STUDENT","TEACHER"}) {
            String table=role.equals("STUDENT")?"students":"teachers";
            try(Cursor c=db.rawQuery("SELECT id,first_name,last_name FROM "+table+" ORDER BY id",null)) {
                while(c.moveToNext()) ensurePersonalAccount(db,role,c.getLong(0),c.getString(1),c.getString(2));
            }
        }
    }
    static void ensurePersonalAccount(SQLiteDatabase db,String role,long id,String first,String last) {
        try(Cursor c=db.rawQuery("SELECT 1 FROM personal_accounts WHERE role=? AND person_id=?",new String[]{role,String.valueOf(id)})){if(c.moveToFirst())return;}
        String a=SampleIdentity.latin(first),b=SampleIdentity.latin(last);
        String base=(a.isEmpty()?(role.equals("STUDENT")?"student":"teacher")+id:a)+(b.isEmpty()?"":"."+b);
        String username=base;int suffix=2;
        while(true){try(Cursor c=db.rawQuery("SELECT 1 FROM accounts WHERE username=? COLLATE NOCASE",new String[]{username})){if(!c.moveToFirst())break;}username=base+suffix++;}
        byte[] salt=PasswordHasher.salt();char[] password=(username+"2026!").toCharArray();
        try{ContentValues v=new ContentValues();v.put("username",username);v.put("role",role);v.put("salt",salt);v.put("password_hash",PasswordHasher.hash(password,salt,PasswordHasher.ITERATIONS));v.put("iterations",PasswordHasher.ITERATIONS);
            v.put(role.equals("STUDENT")?"student_id":"teacher_id",id);db.insertOrThrow("accounts",null,v);
            ContentValues link=new ContentValues();link.put("role",role);link.put("person_id",id);link.put("username",username);db.insertOrThrow("personal_accounts",null,link);
        }finally{Arrays.fill(password,'\0');}
    }
    static void removePersonalAccount(SQLiteDatabase db,String role,long id) {
        String username=null;
        try(Cursor c=db.rawQuery("SELECT username FROM personal_accounts WHERE role=? AND person_id=?",new String[]{role,String.valueOf(id)})){if(c.moveToFirst())username=c.getString(0);}
        if(username!=null){db.delete("personal_accounts","role=? AND person_id=?",new String[]{role,String.valueOf(id)});db.delete("accounts","username=?",new String[]{username});}
    }
    private static void addDemo(SQLiteDatabase db, String username, String password, RolePolicy.Role role) {
        byte[] salt = PasswordHasher.salt(); char[] chars = password.toCharArray();
        try {
            ContentValues v = new ContentValues(); v.put("username",username); v.put("role",role.name());
            v.put("salt",salt); v.put("iterations",PasswordHasher.ITERATIONS);
            v.put("password_hash",PasswordHasher.hash(chars,salt,PasswordHasher.ITERATIONS));
            db.insertOrThrow("accounts",null,v);
        } finally { Arrays.fill(chars,'\0'); }
    }
    public RolePolicy.Role authenticate(String username, char[] password) throws AuthenticationException {
        try (Cursor c = helper.getReadableDatabase().rawQuery("SELECT role,salt,password_hash,iterations FROM accounts WHERE username=? COLLATE NOCASE",new String[]{username.trim().toLowerCase(Locale.ROOT)})) {
            if (!c.moveToFirst()) throw new AuthenticationException();
            byte[] actual = PasswordHasher.hash(password,c.getBlob(1),c.getInt(3));
            if (!MessageDigest.isEqual(actual,c.getBlob(2))) throw new AuthenticationException();
            return RolePolicy.Role.valueOf(c.getString(0));
        }
    }
}
