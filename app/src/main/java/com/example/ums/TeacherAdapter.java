package com.example.ums;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import java.util.List;

public final class TeacherAdapter extends ArrayAdapter<Teacher> {
    public TeacherAdapter(Context context, List<Teacher> teachers) { super(context, 0, teachers); }

    @Override public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView == null
                ? LayoutInflater.from(getContext()).inflate(R.layout.item_student, parent, false)
                : convertView;
        Teacher teacher = getItem(position);
        ((TextView) row.findViewById(R.id.student_name)).setText(
                getContext().getString(R.string.student_full_name, teacher.getFirstName(), teacher.getLastName()));
        ((TextView) row.findViewById(R.id.student_details)).setText(teacher.getDepartment().replace("Үлгі дерек", "Бөлім көрсетілмеген"));
        ((TextView) row.findViewById(R.id.student_email)).setText(teacher.getEmail());
        return row;
    }
}
