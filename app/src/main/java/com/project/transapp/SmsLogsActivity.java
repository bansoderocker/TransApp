package com.project.transapp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.content.Intent;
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

import com.google.android.material.chip.ChipGroup;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;
import com.project.transapp.Adapter.SmsAdapter;
import com.project.transapp.Model.BankTxMapping;
import com.project.transapp.Model.SmsMessage;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.os.Handler;
import android.os.Looper;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SmsLogsActivity extends AppCompatActivity {
    private static final int PERMISSION_REQUEST_READ_SMS = 100;
    private SmsAdapter adapter;
    private List<SmsMessage> smsList;
    private List<SmsMessage> allSmsMessages;
    private final List<SmsMessage> filteredSmsMessages = new ArrayList<>();
    private String smsFilter = "Both";
    private final int visibleThreshold = 20;
    private int currentPage = 1;
    private boolean isLoading = false;

    private final Map<String, String> partyNames = new HashMap<>();
    private final Map<String, String> proprietorNames = new HashMap<>();
    private final Map<String, BankTxMapping> mappedSmsMap = new HashMap<>();
    private DatabaseReference bankTxRef, partyRef, proprietorRef;
    private ValueEventListener bankTxListener, partyListener, proprietorListener;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sms_logs);
        SystemBarInsets.apply(this);
        CompanyManager.getInstance().showCompanyBanner(this);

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
        ChipGroup filterGroup = findViewById(R.id.sms_filter_group);
        filterGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.filter_credit) smsFilter = "Credit";
            else if (checkedId == R.id.filter_debit) smsFilter = "Debit";
            else smsFilter = "Both";
            applySmsFilter();
        });
        adapter = new SmsAdapter(this, smsList, this::onSmsClicked, this::onSmsRemap);
        recyclerView.setAdapter(adapter);

        listenToMappedTransactions();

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

    private void listenToMappedTransactions() {
        if (!CompanyManager.getInstance().hasActiveCompany()) return;

        partyRef = CompanyManager.getInstance().getCompanyReference("party");
        proprietorRef = CompanyManager.getInstance().getCompanyReference("proprietor");
        bankTxRef = CompanyManager.getInstance().getCompanyReference("wallet/BankTransaction");

        partyListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                partyNames.clear();
                for (DataSnapshot item : snapshot.getChildren()) {
                    String key = item.getKey();
                    String name = item.child("partyName").getValue(String.class);
                    if (name == null) name = item.child("name").getValue(String.class);
                    if (key != null && name != null) {
                        partyNames.put(key, name);
                    }
                }
                updateMappedData();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };

        proprietorListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                proprietorNames.clear();
                for (DataSnapshot item : snapshot.getChildren()) {
                    String key = item.getKey();
                    String name = item.child("proprietorName").getValue(String.class);
                    if (name == null) name = item.child("name").getValue(String.class);
                    if (key != null && name != null) proprietorNames.put(key, name);
                }
                updateMappedData();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };

        bankTxListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                mappedSmsMap.clear();
                for (DataSnapshot item : snapshot.getChildren()) {
                    String key = item.getKey();
                    if (key == null) continue;
                    Long deleted = item.child("isdeleted").getValue(Long.class);
                    if (deleted != null && deleted == 1L) continue;

                    String proprietorId = item.child("proprietor").getValue(String.class);
                    String partyId = item.child("party").getValue(String.class);
                    String pDate = item.child("paymentDate").getValue(String.class);
                    Double pAmt = item.child("paymentAmount").getValue(Double.class);
                    String txRef = item.child("transactionRef").getValue(String.class);
                    String smsId = item.child("mappedSmsId").getValue(String.class);
                    String body = item.child("smsBody").getValue(String.class);
                    String remark = item.child("remark").getValue(String.class);

                    String partyName = partyNames.get(partyId);
                    if (partyName == null) partyName = "Not found";
                    String proprietorName = proprietorNames.get(proprietorId);

                    BankTxMapping mapping = new BankTxMapping(
                            key, partyId, partyName, proprietorId, proprietorName, pDate,
                            pAmt != null ? pAmt : 0d, txRef != null ? txRef : "",
                            smsId != null ? smsId : "", body != null ? body : "", remark != null ? remark : ""
                    );

                    if (smsId != null && !smsId.isEmpty()) {
                        mappedSmsMap.put(smsId, mapping);
                    }
                    if (txRef != null && !txRef.isEmpty()) {
                        mappedSmsMap.put(txRef, mapping);
                    }
                }
                updateMappedData();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };

        partyRef.addValueEventListener(partyListener);
        proprietorRef.addValueEventListener(proprietorListener);
        bankTxRef.addValueEventListener(bankTxListener);
    }

    private void updateMappedData() {
        for (Map.Entry<String, BankTxMapping> entry : mappedSmsMap.entrySet()) {
            BankTxMapping mapping = entry.getValue();
            String partyName = mapping.getPartyId() == null ? null : partyNames.get(mapping.getPartyId());
            String proprietorName = mapping.getProprietorId() == null ? null : proprietorNames.get(mapping.getProprietorId());
            if (partyName != null || proprietorName != null) {
                BankTxMapping updated = new BankTxMapping(
                        mapping.getTransactionKey(), mapping.getPartyId(),
                        partyName != null ? partyName : mapping.getPartyName(),
                        mapping.getProprietorId(), proprietorName != null ? proprietorName : mapping.getProprietorName(),
                        mapping.getPaymentDate(), mapping.getPaymentAmount(),
                        mapping.getTransactionRef(), mapping.getMappedSmsId(), mapping.getSmsBody(), mapping.getRemark()
                );
                entry.setValue(updated);
            }
        }
        if (adapter != null) {
            adapter.setMappedData(mappedSmsMap);
        }
    }

    private void onSmsRemap(SmsMessage sms, BankTxMapping mapping) {
        Intent intent = new Intent(this, BankTransactionActivity.class);
        intent.putExtra("EXTRA_TRANSACTION_KEY", mapping.getTransactionKey());
        intent.putExtra("EXTRA_DATE", mapping.getPaymentDate());
        intent.putExtra("EXTRA_AMOUNT", String.valueOf(mapping.getPaymentAmount()));
        intent.putExtra("EXTRA_TRANSACTION_REF", mapping.getTransactionRef());
        intent.putExtra("EXTRA_SMS_ID", sms.getId());
        intent.putExtra("EXTRA_SMS_BODY", sms.getBody());
        intent.putExtra("EXTRA_IS_REMAP", true);
        intent.putExtra("EXTRA_PROPRIETOR_ID", mapping.getProprietorId());
        intent.putExtra("EXTRA_PARTY_ID", mapping.getPartyId());
        intent.putExtra("EXTRA_REMARK", mapping.getRemark());
        intent.putExtra("AUTO_OPEN_FORM", true);
        startActivity(intent);
    }

    private void onSmsClicked(SmsMessage sms) {
        BankTxMapping mapping = adapter != null ? adapter.getMappingForSms(sms) : null;
        if (mapping != null) {
            Toast.makeText(this, "Mapped to " + mapping.getPartyName() + ". Opening edit mode to re-map.", Toast.LENGTH_SHORT).show();
            onSmsRemap(sms, mapping);
            return;
        }

        if (!"Credit".equalsIgnoreCase(sms.getType())) {
            Toast.makeText(this, "Please select a Credit SMS to add bank transaction", Toast.LENGTH_SHORT).show();
            return;
        }

        String formattedDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(sms.getTimestamp() > 0 ? sms.getTimestamp() : System.currentTimeMillis()));
        String amountStr = extractAmount(sms.getBody());
        String refStr = extractTransactionRef(sms.getBody());

        Intent intent = new Intent(this, BankTransactionActivity.class);
        intent.putExtra("EXTRA_DATE", formattedDate);
        intent.putExtra("EXTRA_AMOUNT", amountStr);
        intent.putExtra("EXTRA_TRANSACTION_REF", refStr);
        intent.putExtra("EXTRA_SMS_ID", sms.getId());
        intent.putExtra("EXTRA_SMS_BODY", sms.getBody());
        intent.putExtra("AUTO_OPEN_FORM", true);
        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
        if (partyRef != null && partyListener != null) partyRef.removeEventListener(partyListener);
        if (proprietorRef != null && proprietorListener != null) proprietorRef.removeEventListener(proprietorListener);
        if (bankTxRef != null && bankTxListener != null) bankTxRef.removeEventListener(bankTxListener);
        super.onDestroy();
    }

    private String extractAmount(String body) {
        if (body == null || body.isEmpty()) return "";

        Pattern pattern = Pattern.compile("(?i)(?:rs\\.?|inr\\.?|amt\\.?|credited\\s+by|credited\\s+with|amount)\\s*:?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)");
        Matcher matcher = pattern.matcher(body);
        if (matcher.find()) {
            String match = matcher.group(1);
            if (match != null) {
                return match.replace(",", "").trim();
            }
        }

        Pattern fallbackPattern = Pattern.compile("([0-9,]+\\.[0-9]{2})");
        Matcher fallbackMatcher = fallbackPattern.matcher(body);
        if (fallbackMatcher.find()) {
            String match = fallbackMatcher.group(1);
            if (match != null) {
                return match.replace(",", "").trim();
            }
        }

        return "";
    }

    private String extractTransactionRef(String body) {
        if (body == null || body.isEmpty()) return "";

        Pattern pattern = Pattern.compile("(?i)(?:ref(?:erence)?(?:\\s*no|\\s*num|\\s*id)?|utr|txn(?:\\s*id)?|upi\\s*ref(?:\\s*no)?)\\s*[:#.\\-]?\\s*([a-zA-Z0-9]{4,})");
        Matcher matcher = pattern.matcher(body);
        if (matcher.find()) {
            String match = matcher.group(1);
            if (match != null) {
                return match.trim();
            }
        }

        return "";
    }

    private void loadSmsMessages() {
        executor.execute(() -> {
            List<SmsMessage> tempMessages = new ArrayList<>();
            ContentResolver contentResolver = getContentResolver();
            Uri uri = Uri.parse("content://sms");
            String[] projection = new String[]{
                    Telephony.Sms._ID,
                    Telephony.Sms.ADDRESS,
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE
            };

            Cursor cursor = contentResolver.query(uri, projection, null, null, "date DESC");

            if (cursor != null) {
                SimpleDateFormat dateFormat = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault());
                while (cursor.moveToNext()) {
                    String id = cursor.getString(0);
                    String address = cursor.getString(1);
                    String body = cursor.getString(2);
                    long dateLong = cursor.getLong(3);

                    if (isCreditOrDebitSms(body)) {
                        String formattedDate;
                        try {
                            formattedDate = dateFormat.format(new Date(dateLong));
                        } catch (Exception e) {
                            AppLogger.logError("SmsLogsActivity.loadSmsMessages", e);
                            formattedDate = String.valueOf(dateLong);
                        }

                        String type = determineSmsType(body);
                        tempMessages.add(new SmsMessage(id, address != null ? address : "Unknown", body, formattedDate, type, dateLong));
                    }
                }
                cursor.close();
            }

            mainHandler.post(() -> {
                allSmsMessages.clear();
                allSmsMessages.addAll(tempMessages);
                applySmsFilter();
            });
        });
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
        int end = Math.min(start + visibleThreshold, filteredSmsMessages.size());

        if (start < filteredSmsMessages.size()) {
            for (int i = start; i < end; i++) {
                smsList.add(filteredSmsMessages.get(i));
            }
            adapter.notifyDataSetChanged();
            currentPage++;
        }
        isLoading = false;
    }

    private void applySmsFilter() {
        filteredSmsMessages.clear();
        for (SmsMessage sms : allSmsMessages) {
            if ("Both".equals(smsFilter) || smsFilter.equalsIgnoreCase(sms.getType())) {
                filteredSmsMessages.add(sms);
            }
        }
        smsList.clear();
        currentPage = 1;
        if (adapter != null) adapter.notifyDataSetChanged();
        loadMoreSms();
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
