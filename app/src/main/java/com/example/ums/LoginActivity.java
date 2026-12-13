package com.example.ums;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class LoginActivity extends AppCompatActivity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Session.isLoggedIn()) { openMain(); return; }
        setContentView(R.layout.activity_login);
        EditText username=findViewById(R.id.login_username), password=findViewById(R.id.login_password);
        TextView error=findViewById(R.id.login_error); Button button=findViewById(R.id.login_button);
        button.setOnClickListener(v -> {
            String name=username.getText().toString().trim(); char[] secret=password.getText().toString().toCharArray();
            if (name.isEmpty() || secret.length==0) { Arrays.fill(secret,'\0'); error.setText(R.string.login_required); return; }
            button.setEnabled(false); error.setText("");
            worker.execute(() -> {
                StudentDatabase db=new StudentDatabase(getApplicationContext());
                try {
                    AuthRepository auth=new AuthRepository(db);
                    RolePolicy.Role role=auth.authenticate(name,secret);
                    long studentId=role==RolePolicy.Role.STUDENT ? auth.studentIdFor(name) : 0;
                    long teacherId=role==RolePolicy.Role.TEACHER ? auth.teacherIdFor(name) : 0;
                    runOnUiThread(() -> { if (!isFinishing()&&!isDestroyed()) { if(role==RolePolicy.Role.STUDENT) Session.loginStudent(studentId); else if(role==RolePolicy.Role.TEACHER) Session.loginTeacher(teacherId); else Session.login(role); openMain(); } });
                } catch (AuthenticationException e) {
                    runOnUiThread(() -> { if (!isFinishing()&&!isDestroyed()) { error.setText(R.string.login_invalid); button.setEnabled(true); } });
                } catch (RuntimeException e) {
                    runOnUiThread(() -> { if (!isFinishing()&&!isDestroyed()) { error.setText(R.string.database_error); button.setEnabled(true); } });
                } finally { Arrays.fill(secret,'\0'); db.close(); }
            });
        });
    }
    private void openMain() { startActivity(new Intent(this,Session.role()==RolePolicy.Role.STUDENT ? StudentPortalActivity.class : MainActivity.class)); finish(); }
    @Override protected void onDestroy() { worker.shutdown(); super.onDestroy(); }
}
