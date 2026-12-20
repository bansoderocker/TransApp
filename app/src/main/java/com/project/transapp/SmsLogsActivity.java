package com.project.transapp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Telephony;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.project.transapp.Adapter.SmsAdapter;
import com.project.transapp.Model.SmsMessage;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SmsLogsActivity extends AppCompatActivity {
    private static final int PERMISSION_REQUEST_READ_SMS = 100;
    private SmsAdapter adapter;
    private List<SmsMessage> smsList;
    private List<SmsMessage> allSmsMessages;
    private final int visibleThreshold = 20;
    private int currentPage = 1;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sms_logs);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Credit & Debit SMS Logs");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        RecyclerView recyclerView = findViewById(R.id.recyclerView);
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        recyclerView.setLayoutManager(layoutManager);

        smsList = new ArrayList<>();
        allSmsMessages = new ArrayList<>();
        adapter = new SmsAdapter(this, smsList);
        recyclerView.setAdapter(adapter);

        // Check permission and load SMS
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED) {
            loadSmsMessages();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.READ_SMS}, PERMISSION_REQUEST_READ_SMS);
        }

        // On-scroll listener for lazy loading (infinite scroll)
        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);

                if (dy > 0) { // Scrolling down
                    int visibleItemCount = layoutManager.getChildCount();
                    int totalItemCount = layoutManager.getItemCount();
                    int pastVisiblesItems = layoutManager.findFirstVisibleItemPosition();

                    if (!isLoading) {
                        if ((visibleItemCount + pastVisiblesItems) >= totalItemCount) {
                            loadMoreSms();
                        }
                    }
                }
            }
        });
    }

    private void loadSmsMessages() {
        allSmsMessages.clear();
        ContentResolver contentResolver = getContentResolver();
        Uri uri = Uri.parse("content://sms");
        Cursor cursor = contentResolver.query(uri, null, null, null, "date DESC");

        if (cursor != null) {
            while (cursor.moveToNext()) {
                @SuppressLint("Range") String id = cursor.getString(cursor.getColumnIndex(Telephony.Sms._ID));
                @SuppressLint("Range") String address = cursor.getString(cursor.getColumnIndex(Telephony.Sms.ADDRESS));
                @SuppressLint("Range") String body = cursor.getString(cursor.getColumnIndex(Telephony.Sms.BODY));
                @SuppressLint("Range") long dateLong = cursor.getLong(cursor.getColumnIndex(Telephony.Sms.DATE));

                if (isCreditOrDebitSms(body)) {
                    String formattedDate;
                    try {
                        formattedDate = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(new Date(dateLong));
                    } catch (Exception e) {
                        AppLogger.logError("SmsLogsActivity.loadSmsMessages", e);
                        formattedDate = String.valueOf(dateLong);
                    }

                    String type = determineSmsType(body);
                    allSmsMessages.add(new SmsMessage(id, address != null ? address : "Unknown", body, formattedDate, type));
                }
            }
            cursor.close();
        }

        // Load first batch
        currentPage = 1;
        loadMoreSms();
    }

    private boolean isCreditOrDebitSms(String body) {
        if (body == null) return false;
        String lower = body.toLowerCase(Locale.getDefault());
        return lower.contains("credited") || lower.contains("debited") ||
                lower.contains("cr") || lower.contains("dr") ||
                lower.contains("received") || lower.contains("paid") ||
                lower.contains("spent") || lower.contains("a/c") ||
                lower.contains("rs.") || lower.contains("inr") ||
                lower.contains("account");
    }

    private String determineSmsType(String body) {
        if (body == null) return "Credit";
        String lower = body.toLowerCase(Locale.getDefault());
        if (lower.contains("debited") || lower.contains("dr") || lower.contains("spent") ||
                lower.contains("paid") || lower.contains("deducted") || lower.contains("withdrawn")) {
            return "Debit";
        }
        return "Credit";
    }

    @SuppressLint("NotifyDataSetChanged")
    private void loadMoreSms() {
        isLoading = true;
        int start = (currentPage - 1) * visibleThreshold;
        int end = Math.min(start + visibleThreshold, allSmsMessages.size());

        if (start < allSmsMessages.size()) {
            for (int i = start; i < end; i++) {
                smsList.add(allSmsMessages.get(i));
            }
            adapter.notifyDataSetChanged();
            currentPage++;
        }
        isLoading = false;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_READ_SMS) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadSmsMessages();
            } else {
                Toast.makeText(this, "SMS Permission Denied", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
