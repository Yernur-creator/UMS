package com.example.ums;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

/** Shared session gate for all application screens. */
public abstract class SecureActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!Session.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
        } else if (Session.role() == RolePolicy.Role.STUDENT && !(this instanceof StudentPortalActivity)) {
            Toast.makeText(this, R.string.access_denied, Toast.LENGTH_SHORT).show();
            finish();
        } else if (adminOnly() && !Session.canManage()) {
            Toast.makeText(this, R.string.access_denied, Toast.LENGTH_SHORT).show();
            finish();
        }
    }
    @Override protected void onResume() {
        super.onResume();
        if (!Session.isLoggedIn()) finish();
    }
    private boolean adminOnly() {
        return this instanceof StudentFormActivity || this instanceof TeacherFormActivity
                || this instanceof GroupFormActivity || this instanceof SubjectFormActivity;
    }
}
