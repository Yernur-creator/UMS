package com.example.ums;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TeacherFormActivity extends SecureActivity {
    public static final String EXTRA_TEACHER_ID = "teacher_id";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TeacherDatabase database;
    private EditText first, last, email, department;
    private Button save;
    private long teacherId;
    private boolean loaded;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_teacher_form);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.form_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        database = new TeacherDatabase(this);
        teacherId = getIntent().getLongExtra(EXTRA_TEACHER_ID, 0);
        first = findViewById(R.id.first_name);
        last = findViewById(R.id.last_name);
        email = findViewById(R.id.email);
        department = findViewById(R.id.department);
        save = findViewById(R.id.save);
        ((TextView) findViewById(R.id.form_title)).setText(teacherId == 0 ? R.string.new_teacher : R.string.edit_teacher);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        save.setOnClickListener(v -> saveTeacher());
        loaded = teacherId == 0 || (state != null && state.getBoolean("loaded"));
        save.setEnabled(loaded);
        if (!loaded) loadTeacher();
    }

    private void loadTeacher() {
        executor.execute(() -> {
            try {
                Teacher teacher = database.getTeacher(teacherId);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (teacher == null) {
                        Toast.makeText(this, R.string.teacher_not_found, Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }
                    first.setText(teacher.getFirstName());
                    last.setText(teacher.getLastName());
                    email.setText(teacher.getEmail());
                    department.setText(teacher.getDepartment());
                    loaded = true;
                    save.setEnabled(true);
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, R.string.database_error, Toast.LENGTH_LONG).show();
                    finish();
                });
            }
        });
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        outState.putBoolean("loaded", loaded);
        super.onSaveInstanceState(outState);
    }

    private boolean required(EditText field) {
        if (!field.getText().toString().trim().isEmpty()) return true;
        field.setError(getString(R.string.required_field));
        return false;
    }

    private void saveTeacher() {
        boolean valid = true;
        for (EditText field : new EditText[]{first, last, email, department}) {
            if (!required(field)) valid = false;
        }
        String emailValue = email.getText().toString().trim();
        if (!emailValue.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(emailValue).matches()) {
            email.setError(getString(R.string.invalid_email));
            valid = false;
        }
        if (!valid) return;
        Teacher teacher = new Teacher(teacherId, first.getText().toString().trim(),
                last.getText().toString().trim(), emailValue, department.getText().toString().trim());
        save.setEnabled(false);
        executor.execute(() -> {
            int outcome;
            try { outcome = database.save(teacher) ? 1 : 0; }
            catch (android.database.sqlite.SQLiteConstraintException error) { outcome = 2; }
            catch (RuntimeException error) { outcome = 0; }
            final int result = outcome;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (result == 1) finish();
                else {
                    save.setEnabled(true);
                    if (result == 2) email.setError(getString(R.string.duplicate_email));
                    else Toast.makeText(this, R.string.database_error, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    @Override protected void onDestroy() {
        executor.execute(() -> database.close());
        executor.shutdown();
        super.onDestroy();
    }
}
