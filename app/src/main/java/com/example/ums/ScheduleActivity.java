package com.example.ums;

import android.database.sqlite.SQLiteConstraintException;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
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
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ScheduleActivity extends SecureActivity {
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private StudentDatabase helper;
    private ScheduleDatabase database;
    private List<AcademicGroup> groups=new ArrayList<>();
    private List<Teacher> teachers=new ArrayList<>();
    private List<Subject> subjects=new ArrayList<>();
    private List<Lesson> lessons=new ArrayList<>();
    private Spinner groupFilter, teacherFilter;
    private ArrayAdapter<String> rows;
    private TextView empty;
    private int generation;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_schedule);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.schedule_root),(v,insets)->{
            Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
        });
        helper=new StudentDatabase(this);database=new ScheduleDatabase(helper);
        groupFilter=findViewById(R.id.filter_group); teacherFilter=findViewById(R.id.filter_teacher);
        empty=findViewById(R.id.empty_schedule);
        rows=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>());
        ListView list=findViewById(R.id.schedule_list);list.setAdapter(rows);
        list.setOnItemClickListener((p,v,pos,id)->actions(lessons.get(pos)));
        findViewById(R.id.back).setOnClickListener(v->finish());
        findViewById(R.id.add_lesson).setVisibility(Session.canManage() ? View.VISIBLE : View.GONE);
        findViewById(R.id.add_lesson).setOnClickListener(v->edit(null));
        AdapterView.OnItemSelectedListener listener=new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent,View v,int pos,long id){refresh();}
            @Override public void onNothingSelected(AdapterView<?> parent){refresh();}
        };
        groupFilter.setOnItemSelectedListener(listener);teacherFilter.setOnItemSelectedListener(listener);
        executor.execute(()->{
            try {
                List<AcademicGroup> gs=new GroupDatabase(helper).getAllGroups();
                List<Teacher> ts=new TeacherDatabase(helper).getAllTeachers();
                List<Subject> ss=new AcademicDatabase(helper).getSubjects();
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;
                    groups=gs;teachers=ts;subjects=ss;
                    List<String> gl=new ArrayList<>(),tl=new ArrayList<>();
                    gl.add(getString(R.string.all_entries));tl.add(getString(R.string.all_entries));
                    for(AcademicGroup g:groups)gl.add(g.name);
                    for(Teacher t:teachers)tl.add(t.getLastName()+" "+t.getFirstName());
                    bind(groupFilter,gl);bind(teacherFilter,tl);refresh();
                });
            } catch(RuntimeException e){error(R.string.database_error);}
        });
    }
    private void bind(Spinner spinner,List<String> data) {
        spinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,data));
    }
    private void refresh() {
        int gi=groupFilter.getSelectedItemPosition()-1,ti=teacherFilter.getSelectedItemPosition()-1;
        Long gid=gi>=0&&gi<groups.size()?groups.get(gi).id:null;
        Long tid=ti>=0&&ti<teachers.size()?teachers.get(ti).id:null;
        int current=++generation;
        executor.execute(()->{
            try {
                List<Lesson> data=database.list(gid,tid);
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed()||current!=generation)return;
                    lessons=data;rows.clear();String[] days=getResources().getStringArray(R.array.weekdays);
                    for(Lesson l:data) rows.add(getString(R.string.schedule_row,days[l.weekday-1],time(l.start),time(l.end),
                            l.room,l.subjectName,l.groupName,l.teacherName,l.sample ? sampleSuffix(l) : ""));
                    empty.setVisibility(data.isEmpty()?View.VISIBLE:View.GONE);
                });
            }catch(RuntimeException e){error(R.string.database_error);}
        });
    }
    private String sampleSuffix(Lesson lesson) {
        String pair = lesson.start >= 780 && lesson.start <= 960 && (lesson.start - 780) % 60 == 0
                ? " · " + getString(R.string.sample_pair, 4 + (lesson.start - 780) / 60) : "";
        return " · " + getString(R.string.sample_label) + pair;
    }
    private static String time(int min){return String.format(Locale.US,"%02d:%02d",min/60,min%60);}
    private static int parse(String value) {
        if(!value.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]"))return -1;
        return Integer.parseInt(value.substring(0,2))*60+Integer.parseInt(value.substring(3));
    }
    private void actions(Lesson lesson) {
        if (!Session.canManage()) return;
        new AlertDialog.Builder(this).setItems(new String[]{getString(R.string.edit),getString(R.string.delete)},(d,which)->{
            if(which==0)edit(lesson);
            else new AlertDialog.Builder(this).setTitle(R.string.delete_lesson).setMessage(R.string.delete_lesson_confirm)
                    .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.delete,(a,b)->executor.execute(()->{
                        try { boolean deleted=database.delete(lesson.id);runOnUiThread(()->{
                            if(!isFinishing()&&!isDestroyed()){if(!deleted)Toast.makeText(this,R.string.database_error,Toast.LENGTH_LONG).show();refresh();}
                        }); }catch(RuntimeException e){error(R.string.database_error);}
                    })).show();
        }).setNegativeButton(R.string.cancel,null).show();
    }
    private void edit(Lesson old) {
        if (!Session.canManage()) return;
        if(groups.isEmpty()||teachers.isEmpty()||subjects.isEmpty()) {
            Toast.makeText(this,R.string.schedule_missing,Toast.LENGTH_LONG).show();return;
        }
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(20*getResources().getDisplayMetrics().density);form.setPadding(pad,0,pad,0);
        Spinner gs=new Spinner(this),ss=new Spinner(this),ts=new Spinner(this),ds=new Spinner(this);
        List<String> gl=new ArrayList<>(),sl=new ArrayList<>(),tl=new ArrayList<>();
        for(AcademicGroup g:groups)gl.add(g.name);
        for(Subject s:subjects)sl.add(s.code+" · "+s.name);
        for(Teacher t:teachers)tl.add(t.getLastName()+" "+t.getFirstName());
        bind(gs,gl);bind(ss,sl);bind(ts,tl);
        ds.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,getResources().getStringArray(R.array.weekdays)));
        label(form,R.string.group_label,gs);label(form,R.string.subject_label,ss);
        label(form,R.string.teacher_label,ts);label(form,R.string.day,ds);
        EditText start=field(form,R.string.start_time),end=field(form,R.string.end_time),room=field(form,R.string.room),term=field(form,R.string.enrollment_semester);
        CheckBox sample=new CheckBox(this);sample.setText(R.string.sample_lesson);sample.setChecked(old!=null&&old.sample);form.addView(sample);
        if(old!=null) {
            for(int i=0;i<groups.size();i++)if(groups.get(i).id==old.groupId)gs.setSelection(i);
            for(int i=0;i<subjects.size();i++)if(subjects.get(i).id==old.subjectId)ss.setSelection(i);
            for(int i=0;i<teachers.size();i++)if(teachers.get(i).id==old.teacherId)ts.setSelection(i);
            ds.setSelection(old.weekday-1);start.setText(time(old.start));end.setText(time(old.end));room.setText(old.room);term.setText(old.semester);
        } else term.setText(subjects.get(0).semester);
        android.widget.ScrollView scroll=new android.widget.ScrollView(this);scroll.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(R.string.schedule_title_form).setView(scroll)
                .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.save,null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            int a=parse(start.getText().toString().trim()),b=parse(end.getText().toString().trim());
            String roomValue=room.getText().toString().trim(),semester=term.getText().toString().trim();
            if(a<0||b<=a){end.setError(getString(R.string.invalid_time));return;}
            if(roomValue.isEmpty()){room.setError(getString(R.string.required_field));return;}
            if(semester.isEmpty()){term.setError(getString(R.string.required_field));return;}
            Lesson item=new Lesson(old==null?0:old.id,subjects.get(ss.getSelectedItemPosition()).id,
                    groups.get(gs.getSelectedItemPosition()).id,teachers.get(ts.getSelectedItemPosition()).id,
                    ds.getSelectedItemPosition()+1,a,b,semester,roomValue,"","","",sample.isChecked());
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            executor.execute(()->{
                try {database.save(item);runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){dialog.dismiss();refresh();}});}
                catch(SQLiteConstraintException e){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    Toast.makeText(this,R.string.schedule_conflict,Toast.LENGTH_LONG).show();}});}
                catch(RuntimeException e){error(R.string.database_error);runOnUiThread(()->{
                    if(!isFinishing()&&!isDestroyed())dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);});}
            });
        }));
        dialog.show();
    }
    private void label(LinearLayout parent,int title,Spinner spinner){
        TextView text=new TextView(this);text.setText(title);parent.addView(text);parent.addView(spinner);
    }
    private EditText field(LinearLayout parent,int hint){EditText input=new EditText(this);input.setHint(hint);input.setSingleLine(true);parent.addView(input);return input;}
    private void error(int message){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())Toast.makeText(this,message,Toast.LENGTH_LONG).show();});}
    @Override protected void onDestroy(){executor.execute(()->database.close());executor.shutdown();super.onDestroy();}
}
