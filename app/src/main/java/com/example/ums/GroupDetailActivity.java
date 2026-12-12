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

public class GroupDetailActivity extends SecureActivity {
    public static final String EXTRA_GROUP_ID = "group_id";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private GroupDatabase database;
    private StudentAdapter adapter;
    private long groupId;
    private AcademicGroup group;
    private int generation;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_group_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.detail_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        groupId = getIntent().getLongExtra(EXTRA_GROUP_ID, 0);
        database = new GroupDatabase(this);
        adapter = new StudentAdapter(this, new ArrayList<>());
        ((ListView) findViewById(R.id.members_list)).setAdapter(adapter);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.edit_group).setVisibility(Session.canManage() ? View.VISIBLE : View.GONE);
        findViewById(R.id.delete_group).setVisibility(Session.canManage() ? View.VISIBLE : View.GONE);
        findViewById(R.id.edit_group).setOnClickListener(v -> {
            if (group == null) return;
            Intent intent = new Intent(this, GroupFormActivity.class);
            intent.putExtra(EXTRA_GROUP_ID, groupId);
            startActivity(intent);
        });
        findViewById(R.id.delete_group).setOnClickListener(v -> confirmDelete());
        findViewById(R.id.group_report).setOnClickListener(v -> {
            Intent intent = new Intent(this, GroupReportActivity.class);
            intent.putExtra(EXTRA_GROUP_ID, groupId);
            startActivity(intent);
        });
    }

    @Override protected void onResume() {
        super.onResume();
        int current = ++generation;
        executor.execute(() -> {
            try {
                AcademicGroup loaded = database.getGroup(groupId);
                List<Student> members = database.getMembers(groupId);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || current != generation) return;
                    if (loaded == null) {
                        Toast.makeText(this, R.string.group_not_found, Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }
                    group = loaded;
                    ((TextView) findViewById(R.id.group_title)).setText(group.name);
                    ((TextView) findViewById(R.id.group_description)).setText(getString(R.string.group_details, group.program, group.course));
                    adapter.clear();
                    adapter.addAll(members);
                    findViewById(R.id.empty_members).setVisibility(members.isEmpty() ? View.VISIBLE : View.GONE);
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

    private void confirmDelete() {
        if (!Session.canManage()) return;
        if (group == null) return;
        new AlertDialog.Builder(this).setTitle(R.string.group_delete_title)
                .setMessage(getString(R.string.group_delete_message, group.name))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> executor.execute(() -> {
                    try {
                        int deleted = database.deleteEmptyGroup(groupId);
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (deleted == 1) finish();
                            else new AlertDialog.Builder(this).setMessage(R.string.group_has_students)
                                    .setPositiveButton(android.R.string.ok, null).show();
                        });
                    } catch (RuntimeException error) {
                        runOnUiThread(() -> {
                            if (!isFinishing() && !isDestroyed())
                                Toast.makeText(this, R.string.database_error, Toast.LENGTH_LONG).show();
                        });
                    }
                })).show();
    }

    @Override protected void onDestroy() {
        executor.execute(() -> database.close());
        executor.shutdown();
        super.onDestroy();
    }
}
