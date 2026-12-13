package com.example.ums;

import android.os.Bundle;
import android.content.Intent;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends SecureActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_main);
        findViewById(R.id.open_students).setOnClickListener(v ->
                startActivity(new Intent(this, StudentsActivity.class)));
        findViewById(R.id.open_teachers).setOnClickListener(v ->
                startActivity(new Intent(this, TeachersActivity.class)));
        findViewById(R.id.open_groups).setOnClickListener(v ->
                startActivity(new Intent(this, GroupsActivity.class)));
        findViewById(R.id.open_subjects).setOnClickListener(v ->
                startActivity(new Intent(this, SubjectsActivity.class)));
        findViewById(R.id.open_journal).setOnClickListener(v -> startActivity(new Intent(this, JournalActivity.class)));
        findViewById(R.id.open_schedule).setOnClickListener(v ->
                startActivity(new Intent(this, ScheduleActivity.class)));
        findViewById(R.id.load_samples).setVisibility(Session.canManage() ? android.view.View.VISIBLE : android.view.View.GONE);
        findViewById(R.id.load_samples).setOnClickListener(v -> { if (Session.canManage()) loadSamples(); });
        findViewById(R.id.logout).setOnClickListener(v -> {
            Session.logout();
            startActivity(new Intent(this, LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
        });
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    @Override protected void onResume() {
        super.onResume();
        android.widget.ScrollView main=findViewById(R.id.main);
        if(main!=null)main.post(() -> main.scrollTo(0,0));
    }

    private void loadSamples() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.load_samples).setMessage(R.string.sample_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (dialog, which) -> {
                    android.view.View button = findViewById(R.id.load_samples);
                    button.setEnabled(false);
                    java.util.concurrent.ExecutorService worker = java.util.concurrent.Executors.newSingleThreadExecutor();
                    worker.execute(() -> {
                        StudentDatabase helper = new StudentDatabase(getApplicationContext());
                        try {
                            SampleSeeder.Result result = new SampleSeeder(helper).run();
                            runOnUiThread(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                button.setEnabled(true);
                                new androidx.appcompat.app.AlertDialog.Builder(this)
                                        .setMessage(getString(R.string.sample_done, result.lessons, result.skipped)
                                                + (result.skippedDetails.isEmpty() ? "" : "\n\n" + android.text.TextUtils.join("\n", result.skippedDetails)))
                                        .setPositiveButton(android.R.string.ok, null).show();
                            });
                        } catch (RuntimeException error) {
                            android.util.Log.e("UMS", "Sample import failed", error);
                            runOnUiThread(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                button.setEnabled(true);
                                new androidx.appcompat.app.AlertDialog.Builder(this).setMessage(R.string.sample_error)
                                        .setPositiveButton(android.R.string.ok, null).show();
                            });
                        } finally {
                            helper.close();
                            worker.shutdown();
                        }
                    });
                }).show();
    }
}