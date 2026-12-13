package com.example.ums;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class StudentPortalActivity extends SecureActivity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private StudentDatabase helper;
    private LinearLayout content;
    private Student student;
    private List<Enrollment> enrollments=new ArrayList<>();
    private List<Lesson> lessons=new ArrayList<>();
    private Long groupId;
    private int page;
    private Enrollment journalSubject;
    private int selectedDay;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if(Session.role()!=RolePolicy.Role.STUDENT || Session.studentId()<=0){finish();return;}
        androidx.core.view.WindowCompat.enableEdgeToEdge(getWindow());
        androidx.core.view.WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        androidx.core.view.WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_student_portal);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.portal_root),(v,insets)->{Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});
        content=findViewById(R.id.portal_content);
        getOnBackPressedDispatcher().addCallback(this,new androidx.activity.OnBackPressedCallback(true){@Override public void handleOnBackPressed(){if(page==8)showPage(7);else if(page!=0)showPage(0);else finish();}});
        findViewById(R.id.nav_home).setOnClickListener(v->showPage(0));
        findViewById(R.id.nav_subjects).setOnClickListener(v->showPage(1));
        findViewById(R.id.nav_schedule).setOnClickListener(v->showPage(2));
        findViewById(R.id.nav_profile).setOnClickListener(v->showPage(3));
        helper=new StudentDatabase(this); text(R.string.loading,18,true);
        final long id=Session.studentId();
        worker.execute(()->{
            try {
                if(!Session.canAccessStudent(id))return;
                Student own=helper.getStudent(id);
                List<Enrollment> grades=new AcademicDatabase(helper).getStudentEnrollments(id);
                Long group=null;
                try(Cursor c=helper.getReadableDatabase().rawQuery("SELECT group_id FROM group_members WHERE student_id=?",new String[]{String.valueOf(id)})){if(c.moveToFirst())group=c.getLong(0);}
                List<Lesson> schedule=group==null?new ArrayList<>():new ScheduleDatabase(helper).list(group,null);
                final Long ownGroup=group;
                runOnUiThread(()->{if(isFinishing()||isDestroyed()||!Session.canAccessStudent(id))return;if(own==null){Toast.makeText(this,R.string.student_not_found,Toast.LENGTH_LONG).show();finish();return;}student=own;enrollments=grades;lessons=schedule;groupId=ownGroup;showPage(page);});
            }catch(RuntimeException e){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())Toast.makeText(this,R.string.database_error,Toast.LENGTH_LONG).show();});}
        });
    }
    private void showPage(int selection){
        if(!Session.isLoggedIn() || Session.role()!=RolePolicy.Role.STUDENT || student==null || !Session.canAccessStudent(student.id))return;
        page=selection; content.removeAllViews();
        int[] nav={R.id.nav_home,R.id.nav_subjects,R.id.nav_schedule,R.id.nav_profile};
        for(int i=0;i<nav.length;i++){
            TextView item=findViewById(nav[i]); boolean selected=i==page;
            item.setBackgroundResource(selected?R.drawable.portal_nav_selected:android.R.color.transparent);
            item.setTextColor(color(selected?"#1762B3":"#526981"));
            item.setTypeface(null,selected?android.graphics.Typeface.BOLD:android.graphics.Typeface.NORMAL);
            item.setSelected(selected);
        }
        ((android.widget.ScrollView)findViewById(R.id.portal_scroll)).scrollTo(0,0);
        if(page==0){
            text(R.string.portal_home,25,true);
            LinearLayout profile=panel();
            label(profile,getString(R.string.portal_welcome),12,true,"#1762B3");
            label(profile,student.getFirstName()+" "+student.getLastName(),22,true,"#17365D");
            label(profile,student.getGroupName()==null?getString(R.string.no_group):student.getGroupName(),15,false,"#526981");
            Double gpa=GpaCalculator.calculate(enrollments);
            LinearLayout metrics=new LinearLayout(this);metrics.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams ml=new LinearLayout.LayoutParams(-1,-2);ml.setMargins(0,dp(12),0,dp(8));content.addView(metrics,ml);
            metric(metrics,"GPA",gpa==null?getString(R.string.portal_no_gpa):String.format(java.util.Locale.US,"%.2f",gpa),true);
            metric(metrics,getString(R.string.portal_nav_subjects),String.valueOf(enrollments.size()),false);
            text(R.string.portal_next,19,true);
            LinearLayout nextCard=panel();
            Calendar now=Calendar.getInstance();int day=((now.get(Calendar.DAY_OF_WEEK)+5)%7)+1;
            Lesson next=NextLesson.find(lessons,day,now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE));
            if(next==null)label(nextCard,groupId==null?getString(R.string.portal_no_group):getString(R.string.empty_schedule),16,false,"#526981");
            else {
                label(nextCard,getResources().getStringArray(R.array.weekdays)[next.weekday-1]+" · "+String.format(java.util.Locale.US,"%02d:%02d",next.start/60,next.start%60),16,true,"#1762B3");
                label(nextCard,next.subjectName,17,true,"#17365D");
                label(nextCard,getString(R.string.schedule_card_room,next.room)+(next.sample?" · "+getString(R.string.sample_label):""),14,false,"#526981");
            }
            text(R.string.portal_weekly_note,14,false);
            text("Бөлімдер",19,true);
            menu();
        }else if(page==1){
            text(R.string.portal_subjects,25,true);
            Double gpa=GpaCalculator.calculate(enrollments);LinearLayout summary=panel();
            label(summary,getString(R.string.portal_gpa_label),13,false,"#526981");
            label(summary,gpa==null?getString(R.string.gpa_insufficient):getString(R.string.gpa_value,gpa),20,true,"#1762B3");
            Button scale=button(R.string.show_scale);scale.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(R.string.show_scale).setMessage(R.string.gpa_policy).setPositiveButton(android.R.string.ok,null).show());
            subjectList();
        }else if(page==2){
            text(R.string.portal_schedule,25,true);text(R.string.portal_weekly_note,14,false);
            if(groupId==null)card(getString(R.string.portal_no_group));
            else if(lessons.isEmpty())card(getString(R.string.empty_schedule));
            else schedulePicker();
        }else if(page==4 || page==5){
            academicPage(page==4);
        }else if(page==6){
            tasksPage();
        }else if(page==7){
            journalPage();
        }else if(page==8){
            journalDetail();
        }else{
            text(R.string.portal_profile,25,true);
            LinearLayout identity=panel();label(identity,student.getFirstName()+" "+student.getLastName(),21,true,"#17365D");
            label(identity,student.getGroupName()==null?getString(R.string.no_group):student.getGroupName(),15,false,"#526981");
            LinearLayout details=panel();
            profileField(details,getString(R.string.major),student.getMajor());
            profileField(details,getString(R.string.portal_course),String.valueOf(student.course));
            profileField(details,getString(R.string.email),student.getEmail());
            Button logout=button(R.string.logout);logout.setOnClickListener(v->{Session.logout();startActivity(new Intent(this,LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));finish();});
        }
    }
    private void subjectList(){
        if(enrollments.isEmpty()){card(getString(R.string.empty_enrollments));return;}
        List<String> terms=new ArrayList<>();terms.add("Барлық семестрлер");terms.addAll(StudentAcademicSummary.bySemester(enrollments).keySet());
        Spinner filter=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,terms);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);filter.setAdapter(adapter);filter.setContentDescription("Семестрді таңдау");content.addView(filter,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);content.addView(results);
        filter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            @Override public void onNothingSelected(AdapterView<?> parent) { }
            @Override public void onItemSelected(AdapterView<?> parent,View view,int position,long id){
                results.removeAllViews();
                for(Enrollment e:enrollments){
                    String term=e.semester==null || e.semester.trim().isEmpty()?"Семестр көрсетілмеген":e.semester;
                    if(position>0 && !term.equals(terms.get(position)))continue;
                LinearLayout subject=panel(results);
                subject.setClickable(true); subject.setFocusable(true);
                subject.setOnClickListener(v -> new AlertDialog.Builder(StudentPortalActivity.this).setTitle(e.subjectName).setMessage(getString(R.string.portal_subject_meta,e.credits,e.semester)+"\n"+(e.grade==null?getString(R.string.ungraded):getString(R.string.portal_grade_badge,e.grade))).setPositiveButton(android.R.string.ok,null).show());
                label(subject,e.subjectName,17,true,"#17365D");
                label(subject,getString(R.string.portal_subject_meta,e.credits,e.semester),14,false,"#526981");
                TextView badge=label(subject,e.grade==null?getString(R.string.ungraded):getString(R.string.portal_grade_badge,e.grade),14,true,e.grade==null?"#526981":"#1762B3");
                badge.setBackgroundResource(R.drawable.portal_metric);badge.setPadding(dp(10),dp(5),dp(10),dp(5));
                LinearLayout.LayoutParams badgeLayout=new LinearLayout.LayoutParams(-2,-2);badgeLayout.setMargins(0,dp(8),0,0);badge.setLayoutParams(badgeLayout);
            }
            }
        });
    }
    private void menu(){
        String[] titles={"Пәндер", "Кесте", "Транскрипт", "Оқу жоспары", "Тапсырмалар", "Журнал", "Профиль"};
        int[] icons={R.drawable.nav_subjects,R.drawable.nav_schedule,R.drawable.nav_document,R.drawable.nav_document,R.drawable.nav_tasks,R.drawable.nav_document,R.drawable.nav_profile};
        int[] destinations={1,2,4,5,6,7,3};
        for(int row=0;row<4;row++){
            LinearLayout line=new LinearLayout(this); line.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(line,new LinearLayout.LayoutParams(-1,-2));
            for(int col=0;col<2;col++){
                int index=row*2+col; if(index>=titles.length) break; TextView item=new TextView(this);
                item.setText(titles[index]);item.setTextSize(15);item.setTextColor(color("#17365D"));
                item.setGravity(android.view.Gravity.CENTER);item.setBackgroundResource(R.drawable.home_card);
                item.setCompoundDrawablesWithIntrinsicBounds(0,icons[index],0,0);item.setCompoundDrawablePadding(dp(8));
                item.setPadding(dp(8),dp(14),dp(8),dp(14));item.setMinHeight(dp(92));
                item.setClickable(true);item.setFocusable(true);item.setOnClickListener(v->showPage(destinations[index]));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(0,dp(6),col==0?dp(8):0,dp(4));line.addView(item,lp);
            }
        }
    }
    private void schedulePicker(){
        List<String> days=new ArrayList<>();days.add("Барлық күндер");
        java.util.Collections.addAll(days,getResources().getStringArray(R.array.weekdays));
        Spinner picker=new Spinner(this);ArrayAdapter<String> choices=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,days);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);picker.setAdapter(choices);
        picker.setContentDescription("Кесте күнін таңдау");content.addView(picker,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);content.addView(results);
        picker.setSelection(selectedDay);picker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            @Override public void onNothingSelected(AdapterView<?> parent) { }
            @Override public void onItemSelected(AdapterView<?> parent,View view,int position,long id){
                selectedDay=position;results.removeAllViews();ScheduleAdapter adapter=new ScheduleAdapter(StudentPortalActivity.this);adapter.submit(lessons);
                for(int i=0;i<adapter.getCount();i++)if(position==0 || adapter.getItem(i).day==position)results.addView(adapter.getView(i,null,results));
            }
        });
    }
    private void academicPage(boolean transcript){
        text(transcript?"Транскрипт":"Оқу жоспары",25,true);
        text(transcript?"Қолда бар тіркелулер мен қорытынды бағалар. Оқу жылы және пәннің оқылған курсы көрсетілмеген.":"Тіркелген пәндер көрсетіледі. Ресми оқу жоспары мен пәннің оқылған курсы дерекқорда жоқ.",14,false);
        if(transcript){
            LinearLayout summary=panel();Double gpa=GpaCalculator.calculate(enrollments);
            label(summary,gpa==null?getString(R.string.gpa_insufficient):getString(R.string.gpa_value,gpa),20,true,"#1762B3");
            label(summary,"Тіркелген кредит: "+StudentAcademicSummary.credits(enrollments,false)+" · Бағаланған кредит: "+StudentAcademicSummary.credits(enrollments,true),15,false,"#526981");
            Button scale=button(R.string.show_scale);scale.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(R.string.show_scale).setMessage(R.string.gpa_policy).setPositiveButton(android.R.string.ok,null).show());
        }
        if(enrollments.isEmpty()){card(getString(R.string.empty_enrollments));return;}
        if(!transcript){
            text("Шартты үлгі жоспар: курстар мен семестрлер ұсыныс ретінде бөлінді; ресми жоспар емес және тіркелулерге әсер етпейді.",14,false);
            for(int i=0;i<enrollments.size();i++){
                Enrollment e=enrollments.get(i); if(i%3==0)text("ҮЛГІ · "+(1+i/6)+"-курс · "+(1+(i/3)%2)+"-семестр",18,true);
                LinearLayout item=panel();label(item,e.subjectName,16,true,"#17365D");label(item,e.credits+" кредит · қолдағы тіркелу",14,false,"#526981");
            }return;
        }
        for(java.util.Map.Entry<String,List<Enrollment>> term:StudentAcademicSummary.bySemester(enrollments).entrySet()){
            text("Курс көрсетілмеген · "+term.getKey(),18,true);
            for(Enrollment e:term.getValue()){
                LinearLayout item=panel();label(item,e.subjectName,16,true,"#17365D");
                label(item,e.credits+" кредит"+(transcript?" · "+(e.grade==null?getString(R.string.ungraded):getString(R.string.portal_grade_badge,e.grade)):""),14,false,"#526981");
            }
        }
    }
    private void tasksPage(){
        text("Тапсырмалар",25,true);
        text("Жергілікті демо: төмендегі тапсырмалар мен мерзімдер ойдан құрастырылған, сақталмайды және нақты оқу тапсырмалары емес.",14,false);
        if(enrollments.isEmpty()){card("Демо тапсырмалар үшін тіркелген пән жоқ.");return;}
        for(Enrollment e:enrollments){
            String n=e.subjectName.toLowerCase(java.util.Locale.ROOT), title,desc;
            if(n.contains("құқық")){title="Құқықтық жағдаяттарды талдау";desc="Екі тақырыптық сұраққа жауап беріп, бір өмірлік мысалды талдаңыз.";}
            else if(n.contains("бағдарлам")||n.contains("алгоритм")){title="Шағын бағдарлама";desc="Қарапайым есепке бағдарлама жазып, нәтижесін екі мысалда тексеріңіз.";}
            else {title="Тақырып бойынша қысқаша шолу";desc="Пәннің бір тақырыбына қысқаша түсіндірме және екі сұрақ дайындаңыз.";}
            LinearLayout item=panel();label(item,"ҮЛГІ · "+title,17,true,"#1762B3");label(item,e.subjectName,16,true,"#17365D");label(item,desc,14,false,"#526981");
            label(item,"Үлгі мерзім: 31.12.2026 · Үлгі күйі: орындалмаған",14,false,"#526981");
        }
    }
    private void journalPage(){
        text("Менің журналым",25,true);
        text("Күнделікті бағалар GPA-ға әсер етпейді.",14,false);
        if(enrollments.isEmpty()){card(getString(R.string.empty_enrollments));return;}
        java.util.Set<Long> shown=new java.util.HashSet<>();
        for(Enrollment e:enrollments){
            if(!shown.add(e.subjectId))continue;
            LinearLayout item=panel();label(item,e.subjectName,17,true,"#17365D");
            label(item,"Журналды ашу →",14,true,"#1762B3");
            item.setClickable(true);item.setFocusable(true);item.setContentDescription(e.subjectName+" · Журналды ашу");
            item.setOnClickListener(v->{journalSubject=e;showPage(8);});
        }
    }
    private void journalDetail(){
        Enrollment subject=journalSubject;if(subject==null){showPage(7);return;}
        Button back=buttonText("← Артқа");back.setOnClickListener(v->showPage(7));
        text(subject.subjectName,23,true);
        text("Апталық сабақ кестесі",18,true);
        LinearLayout schedule=panel();label(schedule,"Апта күндері көрсетілген, нақты күнтізбелік күн емес.",14,false,"#526981");
        boolean hasLesson=false;
        for(Lesson l:lessons)if(l.subjectId==subject.subjectId){hasLesson=true;
            label(schedule,getResources().getStringArray(R.array.weekdays)[l.weekday-1]+" · "+String.format(java.util.Locale.US,"%02d:%02d – %02d:%02d",l.start/60,l.start%60,l.end/60,l.end%60)+(l.sample?" · ҮЛГІ":""),16,true,"#1762B3");
        }
        if(!hasLesson)label(schedule,"Апталық кестеде сабақ жоқ.",15,false,"#526981");
        text("Күнделікті бағалар",18,true);
        final long id=student.id,subjectId=subject.subjectId;
        worker.execute(()->{try{List<JournalRepository.DailyGrade> marks=new JournalRepository(helper).studentSubjectGrades(id,subjectId);runOnUiThread(()->{
            if(isFinishing()||isDestroyed()||page!=8||journalSubject==null||journalSubject.subjectId!=subjectId||!Session.canAccessStudent(id))return;
            if(marks.isEmpty()){card("Әзірге баға қойылмаған");return;}
            for(JournalRepository.DailyGrade mark:marks){LinearLayout item=panel();label(item,formatJournalDate(mark.date),15,false,"#526981");label(item,mark.grade+" / 100",20,true,"#1762B3");}
        });}catch(RuntimeException ex){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()&&page==8)Toast.makeText(this,R.string.database_error,Toast.LENGTH_LONG).show();});}});
    }
    private String formatJournalDate(String date){
        try{java.text.SimpleDateFormat input=new java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US);input.setLenient(false);
            java.util.Date parsed=input.parse(date);return new java.text.SimpleDateFormat("d MMMM yyyy",new java.util.Locale("kk","KZ")).format(parsed);
        }catch(java.text.ParseException|IllegalArgumentException e){return date;}
    }
    private Button buttonText(String value){Button b=new Button(this,null,com.google.android.material.R.attr.materialButtonOutlinedStyle);b.setText(value);b.setTextColor(color("#1762B3"));b.setAllCaps(false);content.addView(b,new LinearLayout.LayoutParams(-2,-2));return b;}
    private int dp(int value){return (int)(value*getResources().getDisplayMetrics().density+0.5f);}
    private int color(String value){return android.graphics.Color.parseColor(value);}
    private TextView label(LinearLayout parent,String value,int size,boolean bold,String shade){
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color(shade));if(bold)v.setTypeface(null,android.graphics.Typeface.BOLD);v.setPadding(0,dp(3),0,dp(3));parent.addView(v);return v;
    }
    private LinearLayout panel(){return panel(content);}
    private LinearLayout panel(LinearLayout container){
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setBackgroundResource(R.drawable.home_card);panel.setPadding(dp(16),dp(14),dp(16),dp(14));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(8),0,dp(4));container.addView(panel,lp);return panel;
    }
    private void metric(LinearLayout parent,String title,String value,boolean first){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setBackgroundResource(R.drawable.portal_metric);box.setPadding(dp(14),dp(12),dp(14),dp(12));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(first)lp.setMarginEnd(dp(8));parent.addView(box,lp);
        label(box,title,13,false,"#526981");label(box,value,20,true,"#1762B3");
    }
    private void profileField(LinearLayout parent,String title,String value){label(parent,title,12,false,"#526981");label(parent,value==null || value.trim().isEmpty()?getString(R.string.portal_missing):value,16,true,"#17365D");}
    private void text(int id,int size,boolean bold){text(getString(id),size,bold);}
    private void text(String value,int size,boolean bold){TextView v=label(content,value,size,bold,bold?"#17365D":"#526981");v.setPadding(0,dp(8),0,dp(6));}
    private void card(String value){label(panel(),value,16,false,"#526981");}
    private Button button(int label){Button b=new Button(this,null,com.google.android.material.R.attr.materialButtonOutlinedStyle);b.setText(label);b.setTextColor(color("#1762B3"));b.setAllCaps(false);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(8),0,dp(8));content.addView(b,lp);return b;}
    @Override protected void onDestroy(){if(helper!=null)worker.execute(()->helper.close());worker.shutdown();super.onDestroy();}
}
