package com.example.ums;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class JournalActivity extends SecureActivity {
    private StudentDatabase db;
    private JournalRepository journal;
    private LinearLayout root, roster;
    private TextView groupValue, lessonValue, dateValue, rosterTitle;
    private final Map<EditText,String> savedValues=new LinkedHashMap<>();
    private List<Lesson> allLessons=new ArrayList<>();
    private Long groupId;
    private Lesson lesson;
    private String date;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if(Session.role()!=RolePolicy.Role.ADMIN && Session.role()!=RolePolicy.Role.TEACHER){finish();return;}
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        db=new StudentDatabase(this);journal=new JournalRepository(db);
        LinearLayout screen=new LinearLayout(this);screen.setOrientation(LinearLayout.VERTICAL);screen.setBackgroundColor(0xfff3f7fd);
        ViewCompat.setOnApplyWindowInsetsListener(screen,(v,insets)->{Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});
        LinearLayout toolbar=new LinearLayout(this);toolbar.setOrientation(LinearLayout.HORIZONTAL);toolbar.setPadding(dp(12),dp(4),dp(12),dp(4));screen.addView(toolbar);
        Button back=button("← Артқа");back.setContentDescription("Артқа қайту");toolbar.addView(back,new LinearLayout.LayoutParams(0,-2,1));back.setOnClickListener(v->confirmDiscard(this::finish));
        Button home=button("Басты бет");toolbar.addView(home,new LinearLayout.LayoutParams(0,-2,1));home.setOnClickListener(v->confirmDiscard(()->{startActivity(new android.content.Intent(this,MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP));finish();}));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);screen.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(8),dp(20),dp(24));scroll.addView(root);setContentView(screen);
        getOnBackPressedDispatcher().addCallback(this,new androidx.activity.OnBackPressedCallback(true){@Override public void handleOnBackPressed(){confirmDiscard(JournalActivity.this::finish);}});
        label(root,"Сабақ журналы",25,true,0xff17365d);
        label(root,"Топты, сабақты және күнді таңдаңыз. Күнделікті баға қорытынды баға мен GPA-ға әсер етпейді.",14,false,0xff526981);
        try {allLessons=journal.lessons();} catch(RuntimeException e){toast("Сабақтарды ашу мүмкін болмады");finish();return;}
        if(allLessons.isEmpty()){label(root,"Тағайындалған сабақ жоқ.",16,false,0xff526981);return;}
        LinearLayout selection=card(root);
        label(selection,"1 · ТОП",12,true,0xff1762b3);
        groupValue=choice(selection,"Топты таңдаңыз");groupValue.setOnClickListener(v->chooseGroup());
        label(selection,"2 · САБАҚ",12,true,0xff1762b3);
        lessonValue=choice(selection,"Алдымен топты таңдаңыз");lessonValue.setOnClickListener(v->chooseLesson());
        label(selection,"3 · КҮН",12,true,0xff1762b3);
        dateValue=choice(selection,"Сабақ күнін таңдаңыз");dateValue.setOnClickListener(v->chooseDate());
        Button open=button("Студенттерді көрсету");root.addView(open);open.setOnClickListener(v->showRoster());
        rosterTitle=label(root,"",17,true,0xff17365d);
        roster=new LinearLayout(this);roster.setOrientation(LinearLayout.VERTICAL);root.addView(roster);
    }
    private void chooseGroup(){
        Map<Long,String> groups=new LinkedHashMap<>();for(Lesson l:allLessons)groups.put(l.groupId,l.groupName);
        List<Map.Entry<Long,String>> entries=new ArrayList<>(groups.entrySet());java.text.Collator collator=java.text.Collator.getInstance(new Locale("kk","KZ"));entries.sort((a,b)->collator.compare(a.getValue(),b.getValue()));
        List<String> names=new ArrayList<>();for(Map.Entry<Long,String> e:entries)names.add(e.getValue());
        showChoices("Топты таңдаңыз",names,index->{long next=entries.get(index).getKey();if(groupId!=null && groupId==next)return;confirmDiscard(()->{groupId=next;lesson=null;date=null;groupValue.setText(entries.get(index).getValue());lessonValue.setText("Сабақты таңдаңыз");dateValue.setText("Сабақ күнін таңдаңыз");clearRoster();});});
    }
    private void chooseLesson(){
        if(groupId==null){toast("Алдымен топты таңдаңыз");return;}
        List<Lesson> filtered=new ArrayList<>();List<String> names=new ArrayList<>();for(Lesson l:allLessons)if(l.groupId==groupId){filtered.add(l);names.add(lessonText(l).replace("Үлгі-", ""));}
        showChoices("Топтың сабақтары",names,index->{Lesson next=filtered.get(index);if(lesson!=null && lesson.id==next.id)return;confirmDiscard(()->{lesson=next;date=null;lessonValue.setText(lessonText(next).replace("Үлгі-", ""));dateValue.setText("Сабақ күнін таңдаңыз");clearRoster();});});
    }
    private String lessonText(Lesson l){return l.subjectName+"\n"+getResources().getStringArray(R.array.weekdays)[l.weekday-1]+" · "+String.format(Locale.US,"%02d:%02d–%02d:%02d",l.start/60,l.start%60,l.end/60,l.end%60)+" · "+l.room;}
    private void chooseDate(){
        if(lesson==null){toast("Алдымен сабақты таңдаңыз");return;}
        confirmDiscard(()->{Calendar c=Calendar.getInstance();new DatePickerDialog(this,(p,y,m,d)->{String selected=String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d);Calendar chosen=Calendar.getInstance();chosen.set(y,m,d);int day=((chosen.get(Calendar.DAY_OF_WEEK)+5)%7)+1;
            if(day!=lesson.weekday){toast("Күн сабақтың апта күніне сәйкес емес: "+getResources().getStringArray(R.array.weekdays)[lesson.weekday-1]);return;}
            date=selected;dateValue.setText(selected+" · "+getResources().getStringArray(R.array.weekdays)[day-1]);clearRoster();
        },c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show();});
    }
    private void showRoster(){
        if(groupId==null||lesson==null||date==null){toast("Топты, сабақты және күнді таңдаңыз");return;}
        confirmDiscard(()->{clearRoster();try{
            Lesson selected=lesson;String chosen=date;List<JournalRepository.Row> rows=journal.roster(selected.id,chosen);
            rosterTitle.setText("Студенттер · "+rows.size()+"\nТегі бойынша әліпби реті");
            if(rows.isEmpty()){label(roster,"Бұл пәнге тіркелген студент жоқ.",15,false,0xff526981);return;}
            for(int i=0;i<rows.size();i++){
                JournalRepository.Row row=rows.get(i);LinearLayout item=card(roster);
                label(item,(i+1)+". "+row.lastName+" "+row.firstName,16,true,0xff17365d);
                LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);line.setOrientation(LinearLayout.HORIZONTAL);item.addView(line);
                EditText grade=new EditText(this);grade.setSingleLine(true);grade.setInputType(InputType.TYPE_CLASS_NUMBER);grade.setHint("0–100");grade.setContentDescription(row.name+" бағасы");if(row.grade!=null)grade.setText(String.valueOf(row.grade));
                line.addView(grade,new LinearLayout.LayoutParams(0,-2,1));savedValues.put(grade,grade.getText().toString());
                Button save=button("Сақтау");LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMarginStart(dp(12));line.addView(save,lp);
                save.setOnClickListener(v->{try{String value=grade.getText().toString().trim();if(value.isEmpty())throw new IllegalArgumentException("Бағаны енгізіңіз");journal.save(selected.id,row.studentId,chosen,Integer.parseInt(value));savedValues.put(grade,value);grade.setError(null);toast(row.name+": баға сақталды");}catch(RuntimeException e){grade.setError(e instanceof SecurityException?"Рұқсат жоқ":e instanceof NumberFormatException?"0–100 аралығында енгізіңіз":e.getMessage());}});
            }
        }catch(RuntimeException e){toast(e instanceof SecurityException?"Рұқсат жоқ":e.getMessage());}});
    }
    private void clearRoster(){savedValues.clear();roster.removeAllViews();rosterTitle.setText("");}
    private void confirmDiscard(Runnable action){for(Map.Entry<EditText,String> e:savedValues.entrySet())if(!e.getValue().equals(e.getKey().getText().toString())){new AlertDialog.Builder(this).setMessage("Сақталмаған бағалар бар. Өзгерістерден бас тартасыз ба?").setNegativeButton("Болдырмау",null).setPositiveButton("Бас тарту",(d,w)->action.run()).show();return;}action.run();}
    private interface Selected {void select(int position);}
    private void showChoices(String title,List<String> names,Selected selected){ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,names){@Override public View getView(int position,View convert,ViewGroup parent){TextView v=(TextView)super.getView(position,convert,parent);v.setSingleLine(false);v.setPadding(dp(20),dp(14),dp(20),dp(14));return v;}};new AlertDialog.Builder(this).setTitle(title).setAdapter(adapter,(dialog,which)->selected.select(which)).setNegativeButton("Жабу",null).show();}
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private TextView label(LinearLayout parent,String value,int size,boolean bold,int color){TextView t=new TextView(this);t.setText(value.replace("Үлгі-", ""));t.setTextColor(color);t.setTextSize(size);if(bold)t.setTypeface(null,android.graphics.Typeface.BOLD);t.setPadding(0,dp(5),0,dp(5));parent.addView(t);return t;}
    private TextView choice(LinearLayout parent,String value){TextView t=label(parent,value,16,true,0xff17365d);t.setMinHeight(dp(48));t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(dp(12),dp(10),dp(12),dp(10));t.setBackgroundResource(R.drawable.portal_metric);t.setClickable(true);t.setFocusable(true);return t;}
    private LinearLayout card(LinearLayout parent){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setBackgroundResource(R.drawable.home_card);l.setPadding(dp(14),dp(12),dp(14),dp(12));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(8),0,dp(4));parent.addView(l,p);return l;}
    private Button button(String text){Button b=new Button(this);b.setText(text);b.setAllCaps(false);return b;}
    private void toast(String text){Toast.makeText(this,text==null?"Қате пайда болды":text,Toast.LENGTH_LONG).show();}
    @Override protected void onDestroy(){if(db!=null)db.close();super.onDestroy();}
}
