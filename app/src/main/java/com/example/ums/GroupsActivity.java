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

public class GroupsActivity extends SecureActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private GroupDatabase database;
    private GroupAdapter adapter;
    private TextView empty;
    private ListView list;
    private View retry;
    private int loadGeneration;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_groups);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.groups_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        database = new GroupDatabase(this);
        empty = findViewById(R.id.empty_groups);
        retry = findViewById(R.id.retry);
        list = findViewById(R.id.group_list);
        adapter = new GroupAdapter(this, new ArrayList<>());
        list.setAdapter(adapter);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.add_group).setVisibility(Session.canManage() ? View.VISIBLE : View.GONE);
        findViewById(R.id.add_group).setOnClickListener(v ->
                startActivity(new Intent(this, GroupFormActivity.class)));
        retry.setOnClickListener(v -> loadGroups());
        list.setOnItemClickListener((parent, view, position, id) -> showActions(adapter.getItem(position)));
    }

    @Override protected void onResume() {
        super.onResume();
        loadGroups();
    }

    private void loadGroups() {
        int generation = ++loadGeneration;
        empty.setText(R.string.loading);
        empty.setVisibility(View.VISIBLE);
        retry.setVisibility(View.GONE);
        list.setVisibility(View.GONE);
        executor.execute(() -> {
            try {
                List<AcademicGroup> groups = database.getAllGroups();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || generation != loadGeneration) return;
                    adapter.clear();
                    adapter.addAll(groups);
                    empty.setText(R.string.empty_groups);
                    empty.setVisibility(groups.isEmpty() ? View.VISIBLE : View.GONE);
                    list.setVisibility(groups.isEmpty() ? View.GONE : View.VISIBLE);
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

    private void showActions(AcademicGroup group) {
        if (group == null) return;
        Intent intent = new Intent(this, GroupDetailActivity.class);
        intent.putExtra(GroupDetailActivity.EXTRA_GROUP_ID, group.id);
        startActivity(intent);
    }

    @Override protected void onDestroy() {
        executor.execute(() -> database.close());
        executor.shutdown();
        super.onDestroy();
    }
}
