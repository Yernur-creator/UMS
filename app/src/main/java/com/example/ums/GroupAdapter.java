package com.example.ums;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import java.util.List;

public final class GroupAdapter extends ArrayAdapter<AcademicGroup> {
    public GroupAdapter(Context context, List<AcademicGroup> groups) { super(context, 0, groups); }
    @Override public View getView(int position, View view, ViewGroup parent) {
        if (view == null) view = LayoutInflater.from(getContext()).inflate(R.layout.item_student, parent, false);
        AcademicGroup group = getItem(position);
        ((TextView) view.findViewById(R.id.student_name)).setText(group.name);
        ((TextView) view.findViewById(R.id.student_details)).setText(
                getContext().getString(R.string.group_details, group.program, group.course));
        view.findViewById(R.id.student_email).setVisibility(View.GONE);
        return view;
    }
}
