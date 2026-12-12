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

public class StudentFormActivity extends SecureActivity {
    public static final String EXTRA_STUDENT_ID = "student_id";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private StudentDatabase database;
    private EditText first, last, email, major, course;
    private Button save;
    private long studentId;
    private boolean loaded;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_student_form);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.form_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        database = new StudentDatabase(this);
        studentId = getIntent().getLongExtra(EXTRA_STUDENT_ID, 0);
        first = findViewById(R.id.first_name);
        last = findViewById(R.id.last_name);
        email = findViewById(R.id.email);
        major = findViewById(R.id.major);
        course = findViewById(R.id.course);
        save = findViewById(R.id.save);
        ((TextView) findViewById(R.id.form_title)).setText(studentId == 0 ? R.string.new_student : R.string.edit_student);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        save.setOnClickListener(v -> saveStudent());
        loaded = studentId == 0 || (state != null && state.getBoolean("loaded"));
        save.setEnabled(loaded);
        if (!loaded) loadStudent();
    }

    private void loadStudent() {
        executor.execute(() -> {
            try {
                Student student = database.getStudent(studentId);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (student == null) {
                        Toast.makeText(this, R.string.student_not_found, Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }
                    first.setText(student.getFirstName());
                    last.setText(student.getLastName());
                    email.setText(student.getEmail());
                    major.setText(student.getMajor());
                    course.setText(String.valueOf(student.course));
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

    private void saveStudent() {
        boolean valid = true;
        for (EditText field : new EditText[]{first, last, email, major, course}) {
            if (!required(field)) valid = false;
        }
        String emailValue = email.getText().toString().trim();
        if (!emailValue.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(emailValue).matches()) {
            email.setError(getString(R.string.invalid_email));
            valid = false;
        }
        int courseValue = 0;
        String courseText = course.getText().toString().trim();
        if (!courseText.isEmpty()) {
            if (courseText.matches("[1-6]")) courseValue = Integer.parseInt(courseText);
            else {
                course.setError(getString(R.string.invalid_course));
                valid = false;
            }
        }
        if (!valid) return;
        Student student = new Student(studentId, first.getText().toString().trim(),
                last.getText().toString().trim(), emailValue, major.getText().toString().trim(), courseValue);
        save.setEnabled(false);
        executor.execute(() -> {
            int outcome;
            try { outcome = database.save(student) ? 1 : 0; }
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
