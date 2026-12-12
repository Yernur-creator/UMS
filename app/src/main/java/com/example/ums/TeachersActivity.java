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

public class TeachersActivity extends SecureActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TeacherDatabase database;
    private TeacherAdapter adapter;
    private TextView empty;
    private ListView list;
    private View retry;
    private int loadGeneration;
    private List<Teacher> allRecords = new ArrayList<>();
    private boolean ascending = true;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_teachers);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.teachers_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        database = new TeacherDatabase(this);
        empty = findViewById(R.id.empty_teachers);
        retry = findViewById(R.id.retry);
        list = findViewById(R.id.teacher_list);
        adapter = new TeacherAdapter(this, new ArrayList<>());
        list.setAdapter(adapter);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.add_teacher).setVisibility(Session.canManage() ? View.VISIBLE : View.GONE);
        findViewById(R.id.add_teacher).setOnClickListener(v ->
                startActivity(new Intent(this, TeacherFormActivity.class)));
        retry.setOnClickListener(v -> loadTeachers());
        android.widget.EditText search = findViewById(R.id.name_search);
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { applySearch(); }
            public void afterTextChanged(android.text.Editable value) { }
        });
        findViewById(R.id.name_sort).setOnClickListener(v -> {
            ascending = !ascending;
            ((android.widget.Button) v).setText(ascending ? R.string.sort_ascending : R.string.sort_descending);
            applySearch();
        });
        list.setOnItemClickListener((parent, view, position, id) -> showActions(adapter.getItem(position)));
    }

    @Override protected void onResume() {
        super.onResume();
        loadTeachers();
    }

    private void loadTeachers() {
        int generation = ++loadGeneration;
        empty.setText(R.string.loading);
        empty.setVisibility(View.VISIBLE);
        retry.setVisibility(View.GONE);
        list.setVisibility(View.GONE);
        executor.execute(() -> {
            try {
                List<Teacher> teachers = database.getAllTeachers();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || generation != loadGeneration) return;
                    allRecords = teachers;
                    applySearch();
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

    private void applySearch() {
        String query = ((android.widget.EditText) findViewById(R.id.name_search)).getText().toString();
        List<Teacher> filtered = NameSearch.find(allRecords, query, ascending);
        adapter.clear(); adapter.addAll(filtered);
        empty.setText(query.trim().isEmpty() ? R.string.empty_teachers : R.string.no_search_results);
        empty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        list.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void showActions(Teacher teacher) {
        if (teacher == null || !Session.canManage()) return;
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.student_full_name, teacher.getFirstName(), teacher.getLastName()))
                .setItems(new String[]{getString(R.string.edit), getString(R.string.delete)}, (dialog, which) -> {
                    if (which == 0) {
                        Intent intent = new Intent(this, TeacherFormActivity.class);
                        intent.putExtra(TeacherFormActivity.EXTRA_TEACHER_ID, teacher.id);
                        startActivity(intent);
                    } else {
                        confirmDelete(teacher);
                    }
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void confirmDelete(Teacher teacher) {
        if (!Session.canManage()) return;
        new AlertDialog.Builder(this)
                .setTitle(R.string.teacher_delete_title)
                .setMessage(getString(R.string.delete_message, teacher.getFirstName(), teacher.getLastName()))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    ++loadGeneration;
                    executor.execute(() -> {
                        int result;
                        try { result = database.delete(teacher.id) ? 1 : 0; }
                        catch (android.database.sqlite.SQLiteConstraintException error) { result = 2; }
                        catch (RuntimeException error) { result = 0; }
                        final int outcome = result;
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (outcome != 1) Toast.makeText(this, outcome == 2 ? R.string.teacher_delete_blocked : R.string.database_error, Toast.LENGTH_LONG).show();
                            loadTeachers();
                        });
                    });
                }).show();
    }

    @Override protected void onDestroy() {
        executor.execute(() -> database.close());
        executor.shutdown();
        super.onDestroy();
    }
}
