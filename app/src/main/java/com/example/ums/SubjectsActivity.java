package com.example.ums;

import android.content.Intent;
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

public class SubjectsActivity extends SecureActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private AcademicDatabase database;
    private SubjectAdapter adapter;
    private TextView empty;
    private ListView list;
    private View retry;
    private int loadGeneration;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_subjects);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.subjects_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        database = new AcademicDatabase(this);
        empty = findViewById(R.id.empty_subjects);
        retry = findViewById(R.id.retry);
        list = findViewById(R.id.subject_list);
        adapter = new SubjectAdapter(this, new ArrayList<>());
        list.setAdapter(adapter);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.add_subject).setVisibility(Session.canManage() ? View.VISIBLE : View.GONE);
        findViewById(R.id.add_subject).setOnClickListener(v ->
                startActivity(new Intent(this, SubjectFormActivity.class)));
        retry.setOnClickListener(v -> loadSubjects());
        list.setOnItemClickListener((parent, view, position, id) -> showActions(adapter.getItem(position)));
    }

    @Override protected void onResume() {
        super.onResume();
        loadSubjects();
    }

    private void loadSubjects() {
        int generation = ++loadGeneration;
        empty.setText(R.string.loading);
        empty.setVisibility(View.VISIBLE);
        retry.setVisibility(View.GONE);
        list.setVisibility(View.GONE);
        executor.execute(() -> {
            try {
                List<Subject> subjects = database.getSubjects();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || generation != loadGeneration) return;
                    adapter.clear();
                    adapter.addAll(subjects);
                    empty.setText(R.string.empty_subjects);
                    empty.setVisibility(subjects.isEmpty() ? View.VISIBLE : View.GONE);
                    list.setVisibility(subjects.isEmpty() ? View.GONE : View.VISIBLE);
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || generation != loadGeneration) return;
                    empty.setText(R.string.database_error);
                    retry.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private void showActions(Subject subject) {
        if (subject == null) return;
        Intent intent = new Intent(this, SubjectDetailActivity.class);
        intent.putExtra(SubjectDetailActivity.EXTRA_SUBJECT_ID, subject.id);
        startActivity(intent);
    }

    @Override protected void onDestroy() {
        executor.execute(() -> database.close());
        executor.shutdown();
        super.onDestroy();
    }
}
