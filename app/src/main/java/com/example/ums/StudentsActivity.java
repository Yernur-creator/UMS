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

public class StudentsActivity extends SecureActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private StudentDatabase database;
    private StudentAdapter adapter;
    private TextView empty;
    private ListView list;
    private View retry;
    private int loadGeneration;
    private List<Student> allRecords = new ArrayList<>();
    private boolean ascending = true;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_students);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.students_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        database = new StudentDatabase(this);
        empty = findViewById(R.id.empty_students);
        retry = findViewById(R.id.retry);
        list = findViewById(R.id.student_list);
        adapter = new StudentAdapter(this, new ArrayList<>());
        list.setAdapter(adapter);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.add_student).setVisibility(Session.canManage() ? View.VISIBLE : View.GONE);
        findViewById(R.id.add_student).setOnClickListener(v ->
                startActivity(new Intent(this, StudentFormActivity.class)));
        retry.setOnClickListener(v -> loadStudents());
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
        loadStudents();
    }

    private void loadStudents() {
        int generation = ++loadGeneration;
        empty.setText(R.string.loading);
        empty.setVisibility(View.VISIBLE);
        retry.setVisibility(View.GONE);
        list.setVisibility(View.GONE);
        executor.execute(() -> {
            try {
                List<Student> students = database.getAllStudents();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || generation != loadGeneration) return;
                    allRecords = students;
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
        List<Student> filtered = NameSearch.find(allRecords, query, ascending);
        adapter.clear(); adapter.addAll(filtered);
        empty.setText(query.trim().isEmpty() ? R.string.empty_students : R.string.no_search_results);
        empty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        list.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void showActions(Student student) {
        if (student == null) return;
        if (!Session.canManage()) {
            Intent intent = new Intent(this, AcademicResultActivity.class);
            intent.putExtra(AcademicResultActivity.EXTRA_STUDENT_ID, student.id);
            startActivity(intent); return;
        }
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.student_full_name, student.getFirstName(), student.getLastName()))
                .setItems(new String[]{getString(R.string.academic_result), getString(R.string.edit), getString(R.string.assign_group), getString(R.string.delete)}, (dialog, which) -> {
                    if (which == 0) {
                        Intent intent = new Intent(this, AcademicResultActivity.class);
                        intent.putExtra(AcademicResultActivity.EXTRA_STUDENT_ID, student.id);
                        startActivity(intent);
                    } else if (which == 1) {
                        Intent intent = new Intent(this, StudentFormActivity.class);
                        intent.putExtra(StudentFormActivity.EXTRA_STUDENT_ID, student.id);
                        startActivity(intent);
                    } else if (which == 2) {
                        chooseGroup(student);
                    } else {
                        confirmDelete(student);
                    }
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void chooseGroup(Student student) {
        if (!Session.canManage()) return;
        executor.execute(() -> {
            try {
                GroupDatabase groupsDb = new GroupDatabase(database);
                List<AcademicGroup> groups = groupsDb.getAllGroups();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    String[] options = new String[groups.size() + 1];
                    options[0] = getString(R.string.no_group);
                    for (int i = 0; i < groups.size(); i++) options[i + 1] = groups.get(i).name;
                    new AlertDialog.Builder(this).setTitle(R.string.assign_group)
                            .setItems(options, (dialog, index) -> {
                                Long groupId = index == 0 ? null : groups.get(index - 1).id;
                                executor.execute(() -> {
                                    boolean success;
                                    try { groupsDb.assign(student.id, groupId); success = true; }
                                    catch (RuntimeException error) { success = false; }
                                    final boolean result = success;
                                    runOnUiThread(() -> {
                                        if (isFinishing() || isDestroyed()) return;
                                        if (!result) Toast.makeText(this, R.string.database_error, Toast.LENGTH_LONG).show();
                                        loadStudents();
                                    });
                                });
                            }).setNegativeButton(R.string.cancel, null).show();
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed())
                        Toast.makeText(this, R.string.database_error, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void confirmDelete(Student student) {
        if (!Session.canManage()) return;
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_title)
                .setMessage(getString(R.string.delete_message, student.getFirstName(), student.getLastName()))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    ++loadGeneration;
                    executor.execute(() -> {
                        int result;
                        try { result = database.delete(student.id) ? 1 : 0; }
                        catch (android.database.sqlite.SQLiteConstraintException error) { result = 2; }
                        catch (RuntimeException error) { result = 0; }
                        final int outcome = result;
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (outcome != 1) Toast.makeText(this, outcome == 2 ? R.string.student_delete_blocked : R.string.database_error, Toast.LENGTH_LONG).show();
                            loadStudents();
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
