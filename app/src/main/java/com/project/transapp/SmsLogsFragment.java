package com.project.transapp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Telephony;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.project.transapp.Adapter.SmsAdapter;
import com.project.transapp.Model.SmsMessage;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.os.Handler;
import android.os.Looper;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SmsLogsFragment extends Fragment {

    private static final int PERMISSION_REQUEST_READ_SMS = 100;
    private SmsAdapter adapter;
    private List<SmsMessage> smsList;
    private List<SmsMessage> allSmsMessages;
    private final int visibleThreshold = 20;
    private int currentPage = 1;
    private boolean isLoading = false;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_sms_logs, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        RecyclerView recyclerView = view.findViewById(R.id.recyclerView);
        LinearLayoutManager layoutManager = new LinearLayoutManager(requireContext());
        recyclerView.setLayoutManager(layoutManager);

        smsList = new ArrayList<>();
        allSmsMessages = new ArrayList<>();
        adapter = new SmsAdapter(requireContext(), smsList, this::onSmsClicked);
        recyclerView.setAdapter(adapter);

        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED) {
            loadSmsMessages();
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_SMS}, PERMISSION_REQUEST_READ_SMS);
        }

        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                if (dy > 0) {
                    int visibleItemCount = layoutManager.getChildCount();
                    int totalItemCount = layoutManager.getItemCount();
                    int pastVisiblesItems = layoutManager.findFirstVisibleItemPosition();

                    if (!isLoading && (visibleItemCount + pastVisiblesItems) >= totalItemCount) {
                        loadMoreSms();
                    }
                }
            }
        });
    }

    private void onSmsClicked(SmsMessage sms) {
        if (!"Credit".equalsIgnoreCase(sms.getType())) {
            Toast.makeText(requireContext(), "Please select a Credit SMS to add bank transaction", Toast.LENGTH_SHORT).show();
            return;
        }

        String formattedDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(sms.getTimestamp() > 0 ? sms.getTimestamp() : System.currentTimeMillis()));
        String amountStr = extractAmount(sms.getBody());
        String refStr = extractTransactionRef(sms.getBody());

        if (getParentFragment() instanceof TransactionFragment) {
            ((TransactionFragment) getParentFragment()).switchToBankTransaction(formattedDate, amountStr, refStr, sms.getBody());
        } else if (getActivity() instanceof TransactionActivity) {
            ((TransactionActivity) getActivity()).switchToBankTransaction(formattedDate, amountStr, refStr, sms.getBody());
        }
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
        if (!isAdded()) return;
        ContentResolver contentResolver = requireContext().getContentResolver();
        executor.execute(() -> {
            List<SmsMessage> tempMessages = new ArrayList<>();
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
                            AppLogger.logError("SmsLogsFragment.loadSmsMessages", e);
                            formattedDate = String.valueOf(dateLong);
                        }

                        String type = determineSmsType(body);
                        tempMessages.add(new SmsMessage(id, address != null ? address : "Unknown", body, formattedDate, type, dateLong));
                    }
                }
                cursor.close();
            }

            mainHandler.post(() -> {
                if (!isAdded()) return;
                allSmsMessages.clear();
                allSmsMessages.addAll(tempMessages);
                smsList.clear();
                currentPage = 1;
                loadMoreSms();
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
                Toast.makeText(requireContext(), "SMS Permission Denied", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
