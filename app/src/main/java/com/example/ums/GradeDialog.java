package com.example.ums;

import android.content.Context;
import android.text.InputType;
import android.widget.EditText;
import androidx.appcompat.app.AlertDialog;

public final class GradeDialog {
    public interface OnSave { void save(Integer grade); }
    private GradeDialog() { }

    public static void show(Context context, Enrollment enrollment, OnSave onSave) {
        EditText input = new EditText(context);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint(R.string.grade_input);
        if (enrollment.grade != null) input.setText(String.valueOf(enrollment.grade));
        AlertDialog dialog = new AlertDialog.Builder(context).setTitle(R.string.grade_input)
                .setView(input).setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.grade_clear, (d, which) -> onSave.save(null))
                .setPositiveButton(R.string.save, null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            int grade;
            try { grade = Integer.parseInt(text); } catch (NumberFormatException error) { grade = -1; }
            if (grade < 0 || grade > 100) { input.setError(context.getString(R.string.invalid_grade)); return; }
            onSave.save(grade);
            dialog.dismiss();
        }));
        dialog.show();
    }
}
