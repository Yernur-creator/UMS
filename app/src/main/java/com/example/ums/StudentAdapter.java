package com.example.ums;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.List;

public final class StudentAdapter extends ArrayAdapter<Student> {
    public StudentAdapter(Context context, List<Student> students) {
        super(context, 0, students);
    }

    @Override public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView == null
                ? LayoutInflater.from(getContext()).inflate(R.layout.item_student, parent, false)
                : convertView;
        Student student = getItem(position);
        ((TextView) row.findViewById(R.id.student_name)).setText(
                getContext().getString(R.string.student_full_name, student.getFirstName(), student.getLastName())
                        + ((student.getEmail().startsWith("sample-g") && student.getEmail().endsWith("@ums.invalid") || SampleIdentity.isSampleEmail(student.getEmail()))
                        ? " · " + getContext().getString(R.string.sample_label) : ""));
        ((TextView) row.findViewById(R.id.student_details)).setText(
                getContext().getString(R.string.student_details_group, student.getMajor(), student.course,
                        student.getGroupName() == null ? getContext().getString(R.string.no_group) : student.getGroupName()));
        ((TextView) row.findViewById(R.id.student_email)).setText(student.getEmail());
        return row;
    }
}
