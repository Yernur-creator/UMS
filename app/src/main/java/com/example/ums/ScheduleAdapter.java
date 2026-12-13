package com.example.ums;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ScheduleAdapter extends BaseAdapter {
    private final Context context;
    private final List<ScheduleRows.Row> rows=new ArrayList<>();
    ScheduleAdapter(Context context) { this.context=context; }
    void submit(List<Lesson> lessons) { rows.clear(); rows.addAll(ScheduleRows.from(lessons)); notifyDataSetChanged(); }
    @Override public int getCount() { return rows.size(); }
    @Override public ScheduleRows.Row getItem(int position) { return rows.get(position); }
    @Override public long getItemId(int position) { return position; }
    @Override public int getViewTypeCount() { return 2; }
    @Override public int getItemViewType(int position) { return getItem(position).lesson==null ? 0 : 1; }
    @Override public boolean isEnabled(int position) { return getItem(position).lesson!=null; }
    @Override public boolean areAllItemsEnabled() { return false; }
    @Override public View getView(int position,View recycled,ViewGroup parent) {
        ScheduleRows.Row row=getItem(position);
        if (row.lesson==null) {
            View v=recycled==null ? LayoutInflater.from(context).inflate(R.layout.item_schedule_day,parent,false) : recycled;
            ((TextView)v.findViewById(R.id.day_title)).setText(context.getResources().getStringArray(R.array.weekdays)[row.day-1]);
            v.findViewById(R.id.day_empty).setVisibility(row.emptyDay ? View.VISIBLE : View.GONE);
            return v;
        }
        Lesson l=row.lesson;
        View v=recycled==null ? LayoutInflater.from(context).inflate(R.layout.item_schedule_lesson,parent,false) : recycled;
        String time=context.getString(R.string.schedule_card_time,clock(l.start),clock(l.end));
        if(l.sample && l.start>=780 && l.start<=960 && (l.start-780)%60==0)
            time += " · " + context.getString(R.string.sample_pair,4+(l.start-780)/60);
        ((TextView)v.findViewById(R.id.lesson_time)).setText(time);
        ((TextView)v.findViewById(R.id.lesson_subject)).setText(l.subjectName);
        ((TextView)v.findViewById(R.id.lesson_group)).setText(context.getString(R.string.schedule_card_group,l.groupName));
        ((TextView)v.findViewById(R.id.lesson_teacher)).setText(context.getString(R.string.schedule_card_teacher,l.teacherName));
        ((TextView)v.findViewById(R.id.lesson_room)).setText(context.getString(R.string.schedule_card_room,l.room));
        v.findViewById(R.id.lesson_sample).setVisibility(l.sample ? View.VISIBLE : View.GONE);
        return v;
    }
    private String clock(int minutes) { return String.format(Locale.US,"%02d:%02d",minutes/60,minutes%60); }
}
