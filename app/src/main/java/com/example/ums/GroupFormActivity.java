package com.example.ums;

import android.database.sqlite.SQLiteConstraintException;
import android.os.Bundle;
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

public class GroupFormActivity extends SecureActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private GroupDatabase database;
    private EditText name, program, course;
    private Button save;
    private long groupId;
    private boolean loaded;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_group_form);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.form_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        database = new GroupDatabase(this);
        groupId = getIntent().getLongExtra(GroupDetailActivity.EXTRA_GROUP_ID, 0);
        name = findViewById(R.id.group_name);
        program = findViewById(R.id.group_program);
        course = findViewById(R.id.course);
        save = findViewById(R.id.save);
        ((TextView) findViewById(R.id.form_title)).setText(groupId == 0 ? R.string.new_group : R.string.edit_group);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        save.setOnClickListener(v -> saveGroup());
        loaded = groupId == 0 || (state != null && state.getBoolean("loaded"));
        save.setEnabled(loaded);
        if (!loaded) loadGroup();
    }

    private void loadGroup() {
        executor.execute(() -> {
            try {
                AcademicGroup group = database.getGroup(groupId);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (group == null) {
                        Toast.makeText(this, R.string.group_not_found, Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }
                    name.setText(group.name);
                    program.setText(group.program);
                    course.setText(String.valueOf(group.course));
                    loaded = true;
                    save.setEnabled(true);
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, R.string.database_error, Toast.LENGTH_LONG).show();
                        finish();
                    }
                });
            }
        });
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        outState.putBoolean("loaded", loaded);
        super.onSaveInstanceState(outState);
    }

    private void saveGroup() {
        boolean valid = true;
        for (EditText field : new EditText[]{name, program, course}) {
            if (field.getText().toString().trim().isEmpty()) {
                field.setError(getString(R.string.required_field));
                valid = false;
            }
        }
        String courseText = course.getText().toString().trim();
        if (!courseText.isEmpty() && !courseText.matches("[1-6]")) {
            course.setError(getString(R.string.invalid_course));
            valid = false;
        }
        if (!valid) return;
        AcademicGroup group = new AcademicGroup(groupId, name.getText().toString().trim(),
                program.getText().toString().trim(), Integer.parseInt(courseText));
        save.setEnabled(false);
        executor.execute(() -> {
            int result;
            try { result = database.save(group) ? 1 : 0; }
            catch (SQLiteConstraintException error) { result = 2; }
            catch (RuntimeException error) { result = 0; }
            final int outcome = result;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (outcome == 1) finish();
                else {
                    save.setEnabled(true);
                    if (outcome == 2) name.setError(getString(R.string.duplicate_group));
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
