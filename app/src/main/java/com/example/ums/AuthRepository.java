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
