package com.example.ums;

import android.content.Intent;
import android.database.sqlite.SQLiteConstraintException;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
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

public class SubjectDetailActivity extends SecureActivity {
    public static final String EXTRA_SUBJECT_ID = "subject_id";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private AcademicDatabase database;
    private EnrollmentAdapter adapter;
    private Subject subject;
    private long subjectId;
    private int generation;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_subject_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.detail_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom); return insets;
        });
        database = new AcademicDatabase(this);
        subjectId = getIntent().getLongExtra(EXTRA_SUBJECT_ID, 0);
        adapter = new EnrollmentAdapter(this, new ArrayList<>(), false);
        ListView list = findViewById(R.id.enrollment_list);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            Enrollment row = adapter.getItem(pos);
            if (row != null) GradeDialog.show(this, row, grade -> saveGrade(row.id, grade));
        });
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.edit_subject).setVisibility(Session.canManage() ? View.VISIBLE : View.GONE);
        findViewById(R.id.delete_subject).setVisibility(Session.canManage() ? View.VISIBLE : View.GONE);
        findViewById(R.id.edit_subject).setOnClickListener(v -> {
            if (subject == null) return;
            Intent intent = new Intent(this, SubjectFormActivity.class);
            intent.putExtra(EXTRA_SUBJECT_ID, subjectId); startActivity(intent);
        });
        findViewById(R.id.delete_subject).setOnClickListener(v -> confirmDelete());
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        int current = ++generation;
        executor.execute(() -> {
            try {
                Subject found = database.getSubject(subjectId);
                List<Enrollment> rows = database.getSubjectEnrollments(subjectId);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || current != generation) return;
                    if (found == null) { Toast.makeText(this, R.string.subject_not_found, Toast.LENGTH_LONG).show(); finish(); return; }
                    subject = found;
                    ((TextView) findViewById(R.id.subject_title)).setText(found.code + " · " + found.name + (found.code.startsWith("UMS-SAMPLE-") ? " · " + getString(R.string.sample_label) : ""));
                    ((TextView) findViewById(R.id.subject_description)).setText(getString(R.string.subject_info, found.teacherName, found.credits, found.semester));
                    adapter.clear(); adapter.addAll(rows);
                    findViewById(R.id.empty_members).setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                });
            } catch (RuntimeException error) { showError(R.string.database_error); }
        });
    }

    private void saveGrade(long id, Integer grade) {
        executor.execute(() -> {
            try {
                boolean saved = database.setGrade(id, grade);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!saved) Toast.makeText(this, R.string.database_error, Toast.LENGTH_LONG).show();
                    refresh();
                });
            } catch (RuntimeException error) { showError(R.string.database_error); }
        });
    }

    private void confirmDelete() {
        if (!Session.canManage()) return;
        if (subject == null) return;
        new AlertDialog.Builder(this).setTitle(R.string.subject_delete_title)
                .setMessage(getString(R.string.subject_delete_message, subject.name))
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.delete, (dialog, which) ->
                        executor.execute(() -> {
                            try {
                                boolean deleted = database.deleteSubject(subjectId);
                                runOnUiThread(() -> {
                                    if (isFinishing() || isDestroyed()) return;
                                    if (deleted) finish(); else Toast.makeText(this, R.string.database_error, Toast.LENGTH_LONG).show();
                                });
                            } catch (SQLiteConstraintException error) { showError(R.string.subject_delete_blocked); }
                            catch (RuntimeException error) { showError(R.string.database_error); }
                        })).show();
    }

    private void showError(int message) {
        runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) Toast.makeText(this, message, Toast.LENGTH_LONG).show(); });
    }
    @Override protected void onDestroy() {
        executor.execute(() -> database.close()); executor.shutdown(); super.onDestroy();
    }
}
