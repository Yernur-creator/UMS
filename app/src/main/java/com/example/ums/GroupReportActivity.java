package com.example.ums;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GroupReportActivity extends SecureActivity {
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private AcademicService service;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightNavigationBars(true);
        setContentView(R.layout.activity_group_report);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.report_root),(v,insets)->{
            Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
        });
        findViewById(R.id.back).setOnClickListener(v->finish());
        long groupId=getIntent().getLongExtra(GroupDetailActivity.EXTRA_GROUP_ID,0);
        service=new AcademicService(this);
        executor.execute(()->{
            try {
                AcademicGroup group=service.getGroup(groupId);
                if(group==null){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())finish();});return;}
                List<AcademicService.Result> members=service.groupResults(groupId);List<String> rows=new ArrayList<>();
                for(AcademicService.Result result:members) {
                    Student s=result.getStudent(); Double gpa=result.getGpa();
                    rows.add(s.getFirstName()+" "+s.getLastName()+" · "+(Session.role()==RolePolicy.Role.TEACHER ? "Жалпы GPA қолжетімсіз" : (gpa==null?getString(R.string.gpa_insufficient):getString(R.string.gpa_value,gpa))));
                }
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;
                    ((TextView)findViewById(R.id.report_title)).setText(group.name+" · "+getString(R.string.report_title));
                    ((ListView)findViewById(R.id.report_list)).setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,rows));
                    findViewById(R.id.empty_members).setVisibility(rows.isEmpty()?android.view.View.VISIBLE:android.view.View.GONE);
                });
            }catch(RuntimeException e){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())Toast.makeText(this,R.string.database_error,Toast.LENGTH_LONG).show();});}
        });
    }
    @Override protected void onDestroy(){executor.execute(()->service.close());executor.shutdown();super.onDestroy();}
}
