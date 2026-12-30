package com.project.transapp;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class AppLogsActivity extends AppCompatActivity {
    private ValueEventListener logsListener;
    private DatabaseReference logsReference;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_logs);
        SystemBarInsets.apply(this);
        CompanyManager.getInstance().showCompanyBanner(this);
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("App Logs");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        TextView content = findViewById(R.id.logs_content);
        content.setText("Loading logs");
        logsReference = CompanyManager.getInstance().getCompanyReference("logs");
        logsListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                StringBuilder result = new StringBuilder();
                for (DataSnapshot item : snapshot.getChildren()) {
                    result.append(item.child("timestamp").getValue(String.class)).append("\n")
                            .append(item.child("level").getValue(String.class)).append(" � ")
                            .append(item.child("source").getValue(String.class)).append("\n")
                            .append(item.child("message").getValue(String.class)).append("\n\n");
                }
                content.setText(result.length() == 0 ? "No logs found." : result.toString());
            }
            @Override public void onCancelled(DatabaseError error) {
                content.setText("Could not load logs: " + error.getMessage());
            }
        };
        logsReference.limitToLast(100).addValueEventListener(logsListener);
    }

    @Override protected void onDestroy() {
        if (logsReference != null && logsListener != null) logsReference.removeEventListener(logsListener);
        super.onDestroy();
    }
}
