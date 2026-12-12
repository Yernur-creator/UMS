package com.example.ums;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import java.util.List;

public final class EnrollmentAdapter extends ArrayAdapter<Enrollment> {
    private final boolean byStudent;
    public EnrollmentAdapter(Context context, List<Enrollment> rows, boolean byStudent) {
        super(context, 0, rows); this.byStudent = byStudent;
    }
    @Override public View getView(int position, View row, ViewGroup parent) {
        if (row == null) row = LayoutInflater.from(getContext()).inflate(R.layout.item_student, parent, false);
        Enrollment e = getItem(position);
        ((TextView) row.findViewById(R.id.student_name)).setText(byStudent ? e.subjectName + (e.subjectName.startsWith("UMS-SAMPLE-") ? " · " + getContext().getString(R.string.sample_label) : "") : e.studentName);
        ((TextView) row.findViewById(R.id.student_details)).setText(getContext().getString(R.string.enrollment_info,
                byStudent ? e.subjectName : e.studentName, e.credits, e.semester,
                e.grade == null ? getContext().getString(R.string.ungraded) : getContext().getString(R.string.grade_value, e.grade)));
        row.findViewById(R.id.student_email).setVisibility(View.GONE);
        return row;
    }
}
