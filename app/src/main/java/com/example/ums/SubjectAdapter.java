package com.example.ums;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import java.util.List;

public final class SubjectAdapter extends ArrayAdapter<Subject> {
    public SubjectAdapter(Context context, List<Subject> subjects) { super(context, 0, subjects); }
    @Override public View getView(int position, View view, ViewGroup parent) {
        if (view == null) view = LayoutInflater.from(getContext()).inflate(R.layout.item_student, parent, false);
        Subject subject = getItem(position);
        ((TextView) view.findViewById(R.id.student_name)).setText(subject.code + " · " + subject.name + (subject.code.startsWith("UMS-SAMPLE-") ? " · " + getContext().getString(R.string.sample_label) : ""));
        ((TextView) view.findViewById(R.id.student_details)).setText(
                getContext().getString(R.string.subject_info, subject.teacherName, subject.credits, subject.semester));
        view.findViewById(R.id.student_email).setVisibility(View.GONE);
        return view;
    }
}
