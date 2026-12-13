package com.example.ums;

import android.database.sqlite.SQLiteConstraintException;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import android.view.View;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AcademicResultActivity extends SecureActivity {
    public static final String EXTRA_STUDENT_ID = "student_id";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private AcademicService service;
    private EnrollmentAdapter adapter;
    private long studentId;
    private int generation;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_academic_result);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.result_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom); return insets;
        });
        service = new AcademicService(this);
        studentId = getIntent().getLongExtra(EXTRA_STUDENT_ID, 0);
        adapter = new EnrollmentAdapter(this, new ArrayList<>(), true);
        ListView list = findViewById(R.id.enrollment_list);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            Enrollment enrollment = adapter.getItem(pos);
            if (enrollment != null) GradeDialog.show(this, enrollment, grade -> saveGrade(enrollment.id, grade));
        });
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.show_scale).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.show_scale).setMessage(R.string.gpa_policy).setPositiveButton(android.R.string.ok, null).show());
        findViewById(R.id.enroll).setVisibility(Session.canManage() ? View.VISIBLE : View.GONE);
        findViewById(R.id.enroll).setOnClickListener(v -> chooseSubject());
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        int current = ++generation;
        executor.execute(() -> {
            try {
                AcademicService.Result result = service.studentResult(studentId);
                final Student found = result == null ? null : result.getStudent();
                List<Enrollment> rows = result == null ? java.util.Collections.emptyList() : result.getEnrollments();
                Double gpa = result == null ? null : result.getGpa();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || current != generation) return;
                    if (found == null) { Toast.makeText(this, R.string.student_not_found, Toast.LENGTH_LONG).show(); finish(); return; }
                    ((TextView) findViewById(R.id.result_title)).setText(getString(R.string.student_full_name, found.getFirstName(), found.getLastName())
                            + ((found.getEmail().startsWith("sample-g") && found.getEmail().endsWith("@ums.invalid") || SampleIdentity.isSampleEmail(found.getEmail()))
                            ? " · " + getString(R.string.sample_label) : ""));
                    ((TextView) findViewById(R.id.result_group)).setText(found.getGroupName() == null ? getString(R.string.no_group) : found.getGroupName());
                    ((TextView) findViewById(R.id.gpa)).setText(Session.role()==RolePolicy.Role.TEACHER ? "Тек тағайындалған пәндер көрсетіледі; жалпы GPA қолжетімсіз" : (gpa == null ? getString(R.string.gpa_insufficient) : getString(R.string.gpa_value, gpa)));
                    adapter.clear(); adapter.addAll(rows);
                    findViewById(R.id.empty_enrollments).setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                });
            } catch (RuntimeException error) { showError(R.string.database_error); }
        });
    }

    private void chooseSubject() {
        if (!Session.canManage()) return;
        executor.execute(() -> {
            try {
                List<Subject> subjects = service.subjects();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (subjects.isEmpty()) { Toast.makeText(this, R.string.no_subjects, Toast.LENGTH_LONG).show(); return; }
                    String[] labels = new String[subjects.size()];
                    for (int i = 0; i < subjects.size(); i++) labels[i] = subjects.get(i).code + " · " + subjects.get(i).name;
                    new AlertDialog.Builder(this).setTitle(R.string.subjects_title).setItems(labels,
                            (dialog, index) -> chooseSemester(subjects.get(index)))
                            .setNegativeButton(R.string.cancel, null).show();
                });
            } catch (RuntimeException error) { showError(R.string.database_error); }
        });
    }

    private void chooseSemester(Subject subject) {
        EditText input = new EditText(this);
        input.setSingleLine(true); input.setHint(R.string.enrollment_semester); input.setText(subject.semester);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.enrollment_semester).setView(input)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.save, null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String term = input.getText().toString().trim();
            if (term.isEmpty()) { input.setError(getString(R.string.required_field)); return; }
            dialog.dismiss();
            executor.execute(() -> {
                try { service.enroll(studentId, subject.id, term); runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) refresh();
                }); }
                catch (SQLiteConstraintException e) { showError(R.string.enrollment_duplicate); }
                catch (RuntimeException e) { showError(R.string.database_error); }
            });
        }));
        dialog.show();
    }

    private void saveGrade(long id, Integer grade) {
        executor.execute(() -> {
            try {
                boolean saved = service.setGrade(id, grade);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!saved) Toast.makeText(this, R.string.database_error, Toast.LENGTH_LONG).show();
                    refresh();
                });
            } catch (RuntimeException error) { showError(R.string.database_error); }
        });
    }

    private void showError(int message) {
        runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) Toast.makeText(this, message, Toast.LENGTH_LONG).show(); });
    }

    @Override protected void onDestroy() {
        executor.execute(() -> service.close()); executor.shutdown(); super.onDestroy();
    }
}
