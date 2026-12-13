package com.example.ums;

import static org.junit.Assert.*;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class AuthMigrationTest {
    @Test public void migrationKeepsRecordsAndDemoLoginChecksPasswords() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        Assume.assumeTrue("Requires isolatedcheck application ID",context.getPackageName().equals("com.example.ums.isolatedcheck"));
        String name="auth_migration_"+UUID.randomUUID()+".db";
        StudentDatabase seed=new StudentDatabase(context,name);
        SQLiteDatabase db=seed.getWritableDatabase();
        db.execSQL("INSERT INTO students(first_name,last_name,email,major,course) VALUES('Test','Student','test@example.invalid','IT',2)");
        db.execSQL("DROP TABLE accounts");db.execSQL("DROP TABLE sample_entities");db.setVersion(5);seed.close();
        StudentDatabase helper=new StudentDatabase(context,name);
        assertEquals(8,helper.getWritableDatabase().getVersion());
        assertEquals(1,helper.getAllStudents().size());
        AuthRepository auth=new AuthRepository(helper);
        assertEquals(RolePolicy.Role.ADMIN,auth.authenticate("admin","Admin2026!".toCharArray()));
        assertEquals(RolePolicy.Role.TEACHER,auth.authenticate("teacher","Teacher2026!".toCharArray()));
        try { auth.authenticate("teacher","wrong".toCharArray());fail("Wrong password accepted"); }
        catch (AuthenticationException expected) { }
        helper.close();
    }
}
