package com.example.ums;

import android.database.sqlite.SQLiteConstraintException;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SubjectFormActivity extends SecureActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private StudentDatabase helper;
    private AcademicDatabase database;
    private List<Teacher> teachers = new ArrayList<>();
    private EditText code, name, credits, semester;
    private Spinner teacher;
    private Button save;
    private long subjectId;
    private boolean loaded;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_subject_form);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.form_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom); return insets;
        });
        helper = new StudentDatabase(this);
        database = new AcademicDatabase(helper);
        subjectId = getIntent().getLongExtra(SubjectDetailActivity.EXTRA_SUBJECT_ID, 0);
        code = findViewById(R.id.subject_code); name = findViewById(R.id.subject_name);
        credits = findViewById(R.id.credits); semester = findViewById(R.id.semester);
        teacher = findViewById(R.id.teacher_spinner); save = findViewById(R.id.save);
        ((TextView) findViewById(R.id.form_title)).setText(subjectId == 0 ? R.string.new_subject : R.string.edit_subject);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        save.setEnabled(false);
        save.setOnClickListener(v -> saveSubject());
        final boolean restoreFields = state != null && state.getBoolean("loaded");
        final long selectedId = state == null ? 0 : state.getLong("teacher_id");
        executor.execute(() -> {
            try {
                List<Teacher> found = new TeacherDatabase(helper).getAllTeachers();
                Subject subject = subjectId == 0 ? null : database.getSubject(subjectId);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (subjectId != 0 && subject == null) {
                        Toast.makeText(this, R.string.subject_not_found, Toast.LENGTH_LONG).show(); finish(); return;
                    }
                    teachers = found;
                    List<String> names = new ArrayList<>();
                    for (Teacher t : teachers) names.add(t.getFirstName() + " " + t.getLastName() + " · " + t.getDepartment());
                    teacher.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
                    long wanted = selectedId != 0 ? selectedId : subject != null ? subject.teacherId : 0;
                    for (int i = 0; i < teachers.size(); i++) if (teachers.get(i).id == wanted) teacher.setSelection(i);
                    if (subject != null && !restoreFields) {
                        code.setText(subject.code); name.setText(subject.name);
                        credits.setText(String.valueOf(subject.credits)); semester.setText(subject.semester);
                    }
                    loaded = true;
                    save.setEnabled(!teachers.isEmpty());
                    if (teachers.isEmpty()) Toast.makeText(this, R.string.no_teachers, Toast.LENGTH_LONG).show();
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, R.string.database_error, Toast.LENGTH_LONG).show(); finish();
                    }
                });
            }
        });
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("loaded", loaded);
        int index = teacher.getSelectedItemPosition();
        if (index >= 0 && index < teachers.size()) out.putLong("teacher_id", teachers.get(index).id);
        super.onSaveInstanceState(out);
    }

    private void saveSubject() {
        boolean valid = true;
        for (EditText field : new EditText[]{code, name, credits, semester}) {
            if (field.getText().toString().trim().isEmpty()) { field.setError(getString(R.string.required_field)); valid = false; }
        }
        int count = 0;
        try { count = Integer.parseInt(credits.getText().toString().trim()); } catch (NumberFormatException ignored) { }
        if (count <= 0) { credits.setError(getString(R.string.invalid_credits)); valid = false; }
        int index = teacher.getSelectedItemPosition();
        if (index < 0 || index >= teachers.size()) { Toast.makeText(this, R.string.choose_teacher, Toast.LENGTH_LONG).show(); valid = false; }
        if (!valid) return;
        Subject subject = new Subject(subjectId, code.getText().toString().trim(), name.getText().toString().trim(),
                count, semester.getText().toString().trim(), teachers.get(index).id, null);
        save.setEnabled(false);
        executor.execute(() -> {
            int outcome;
            try { outcome = database.saveSubject(subject) ? 1 : 0; }
            catch (SQLiteConstraintException e) { outcome = 2; }
            catch (RuntimeException e) { outcome = 0; }
            final int result = outcome;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (result == 1) finish();
                else { save.setEnabled(true); if (result == 2) code.setError(getString(R.string.duplicate_subject));
                    else Toast.makeText(this, R.string.database_error, Toast.LENGTH_LONG).show(); }
            });
        });
    }

    @Override protected void onDestroy() {
        executor.execute(() -> database.close()); executor.shutdown(); super.onDestroy();
    }
}
