package com.project.transapp;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Filter;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TimeZone;

public class BankTransactionActivity extends AppCompatActivity {

    /** Only the most recent N transactions are downloaded/rendered. Raise it (or remove limitToLast) if you need more. */
    private static final int MAX_ROWS = 200;

    // Firebase
    private DatabaseReference transactionsRef, proprietorRef, partyRef;
    private Query transactionsQuery;
    private ValueEventListener transactionsListener, proprietorListener, partyListener;

    // name -> id (for saving) and id -> name (for showing)
    private final Map<String, String> proprietorIds = new LinkedHashMap<>(), partyIds = new LinkedHashMap<>();
    private final Map<String, String> proprietorNames = new HashMap<>(), partyNames = new HashMap<>();

    private final List<Row> rawRows = new ArrayList<>();
    private boolean transactionsLoaded = false;

    // Formatters are created once (they're expensive) and only used on the main thread
    private final SimpleDateFormat dayFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat utcDayFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
    private final DecimalFormat amountFormat = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));

    // Views
    private NoFilterAdapter proprietorAdapter, partyAdapter;
    private RowAdapter rowAdapter;
    private AutoCompleteTextView proprietor, party;
    private TextInputEditText date, amount, remark;
    private TextInputLayout tilProprietor, tilParty, tilDate, tilAmount;
    private MaterialButton saveButton;
    private MaterialCardView formCard;
    private FloatingActionButton addFab;
    private TextView status;
    private RecyclerView list;
    private LoadingSkeleton.Controller loadingSkeleton;

    // Background SMS Data (not shown to user)
    private String backgroundTransactionRef = "";
    private String backgroundSmsBody = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_bank_transaction);
        SystemBarInsets.apply(this);
        CompanyManager.getInstance().showCompanyBanner(this);

        TimeZone utc = TimeZone.getTimeZone("UTC");
        utcDayFormat.setTimeZone(utc);
        isoFormat.setTimeZone(utc); // the pattern ends in a literal 'Z', so it must really be UTC

        FirebaseDatabase db = FirebaseDatabase.getInstance();
        transactionsRef = CompanyManager.getInstance().getCompanyReference("wallet/BankTransaction");
        transactionsQuery = transactionsRef.limitToLast(MAX_ROWS);
        proprietorRef = CompanyManager.getInstance().getCompanyReference("proprietor");
        partyRef = CompanyManager.getInstance().getCompanyReference("party");

        proprietor = findViewById(R.id.bank_proprietor);
        party = findViewById(R.id.bank_party);
        date = findViewById(R.id.bank_date);
        amount = findViewById(R.id.bank_amount);
        remark = findViewById(R.id.bank_remark);
        status = findViewById(R.id.bank_status);
        list = findViewById(R.id.bank_list);
        saveButton = findViewById(R.id.bank_save);
        formCard = findViewById(R.id.bank_form_card);
        addFab = findViewById(R.id.fab_add_bank_transaction);
        formCard.setVisibility(View.GONE);
        addFab.setOnClickListener(v -> {
            setFieldsReadOnly(false);
            backgroundTransactionRef = "";
            backgroundSmsBody = "";
            proprietor.setText("", false); party.setText("", false);
            date.setText(dayFormat.format(new Date())); amount.setText(""); remark.setText("");
            formCard.setVisibility(View.VISIBLE); addFab.setVisibility(View.GONE);
        });
        findViewById(R.id.bank_close).setOnClickListener(v -> {
            setFieldsReadOnly(false);
            backgroundTransactionRef = "";
            backgroundSmsBody = "";
            formCard.setVisibility(View.GONE);
            addFab.setVisibility(View.VISIBLE);
        });
        tilProprietor = findViewById(R.id.til_proprietor);
        tilParty = findViewById(R.id.til_party);
        tilDate = findViewById(R.id.til_date);
        tilAmount = findViewById(R.id.til_amount);

        // List: one adapter for the whole screen life, updates are diffed instead of rebuilt
        rowAdapter = new RowAdapter();
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setHasFixedSize(true);
        list.setAdapter(rowAdapter);
        loadingSkeleton = LoadingSkeleton.wrap(list);

        // Dropdowns
        proprietorAdapter = new NoFilterAdapter(this);
        partyAdapter = new NoFilterAdapter(this);
        proprietor.setAdapter(proprietorAdapter);
        party.setAdapter(partyAdapter);

        // Date picker (field is read-only; tap the field or the calendar icon)
        date.setText(dayFormat.format(new Date()));
        date.setOnClickListener(v -> showDatePicker());
        tilDate.setEndIconOnClickListener(v -> showDatePicker());

        saveButton.setOnClickListener(v -> save());

        proprietorListener = namesListener("proprietorName", proprietorIds, proprietorNames, proprietorAdapter);
        partyListener = namesListener("partyName", partyIds, partyNames, partyAdapter);
        transactionsListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<Row> loaded = new ArrayList<>();
                for (DataSnapshot item : snapshot.getChildren()) {
                    String key = item.getKey();
                    if (key == null) continue;
                    Long deleted = item.child("isdeleted").getValue(Long.class);
                    if (deleted != null && deleted == 1L) continue;
                    Double paid = item.child("paymentAmount").getValue(Double.class);
                    String refVal = text(item, "transactionRef");
                    if (refVal.isEmpty()) refVal = text(item, "refNo");
                    loaded.add(new Row(key,
                            text(item, "proprietor"), text(item, "party"), text(item, "paymentDate"),
                            paid == null ? 0d : paid, refVal, text(item, "remark")));
                }
                Collections.reverse(loaded); // newest first
                rawRows.clear();
                rawRows.addAll(loaded);
                transactionsLoaded = true;
                renderRows();
                loadingSkeleton.hide();
            }

            @Override public void onCancelled(@NonNull DatabaseError error) { showStatus(error.getMessage()); loadingSkeleton.hide(); }
        };

        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    private void setFieldsReadOnly(boolean readOnly) {
        if (date != null) {
            date.setEnabled(!readOnly);
            date.setFocusable(!readOnly);
            date.setFocusableInTouchMode(!readOnly);
            date.setClickable(!readOnly);
            if (readOnly) {
                date.setOnClickListener(null);
            } else {
                date.setOnClickListener(v -> showDatePicker());
            }
        }
        if (tilDate != null) {
            tilDate.setEnabled(!readOnly);
            if (readOnly) {
                tilDate.setEndIconOnClickListener(null);
                tilDate.setEndIconVisible(false);
            } else {
                tilDate.setEndIconOnClickListener(v -> showDatePicker());
                tilDate.setEndIconVisible(true);
            }
        }
        if (amount != null) {
            amount.setEnabled(!readOnly);
            amount.setFocusable(!readOnly);
            amount.setFocusableInTouchMode(!readOnly);
            amount.setClickable(!readOnly);
        }
        if (tilAmount != null) {
            tilAmount.setEnabled(!readOnly);
        }
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent != null && intent.getBooleanExtra("AUTO_OPEN_FORM", false)) {
            formCard.setVisibility(View.VISIBLE);
            addFab.setVisibility(View.GONE);

            boolean hasSmsDate = intent.hasExtra("EXTRA_DATE");
            boolean hasSmsAmount = intent.hasExtra("EXTRA_AMOUNT");

            if (hasSmsDate) {
                String dateExtra = intent.getStringExtra("EXTRA_DATE");
                if (dateExtra != null && !dateExtra.trim().isEmpty()) {
                    date.setText(dateExtra.trim());
                }
            }

            if (hasSmsAmount) {
                String amountExtra = intent.getStringExtra("EXTRA_AMOUNT");
                if (amountExtra != null && !amountExtra.trim().isEmpty()) {
                    amount.setText(amountExtra.trim());
                }
            }

            if (intent.hasExtra("EXTRA_TRANSACTION_REF")) {
                String refExtra = intent.getStringExtra("EXTRA_TRANSACTION_REF");
                if (refExtra != null) {
                    backgroundTransactionRef = refExtra.trim();
                }
            }

            if (intent.hasExtra("EXTRA_SMS_BODY")) {
                String smsBodyExtra = intent.getStringExtra("EXTRA_SMS_BODY");
                if (smsBodyExtra != null) {
                    backgroundSmsBody = smsBodyExtra.trim();
                }
            }

            // Keep remark field clear so user can add custom additional notes
            remark.setText("");

            setFieldsReadOnly(hasSmsDate || hasSmsAmount);

            proprietor.requestFocus();
        }
    }

    // Listen to Firebase only while the screen is visible (saves battery, data and CPU in the background)
    @Override protected void onStart() {
        super.onStart();
        proprietorRef.addValueEventListener(proprietorListener);
        partyRef.addValueEventListener(partyListener);
        transactionsQuery.addValueEventListener(transactionsListener);
    }

    @Override protected void onStop() {
        proprietorRef.removeEventListener(proprietorListener);
        partyRef.removeEventListener(partyListener);
        transactionsQuery.removeEventListener(transactionsListener);
        super.onStop();
    }

    // ---------------------------------------------------------------- data

    private ValueEventListener namesListener(String nameField, Map<String, String> nameToId,
                                             Map<String, String> idToName, NoFilterAdapter adapter) {
        return new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                nameToId.clear();
                idToName.clear();
                List<String> names = new ArrayList<>();
                for (DataSnapshot item : snapshot.getChildren()) {
                    String name = item.child(nameField).getValue(String.class);
                    if (name == null) name = item.child("name").getValue(String.class);
                    String key = item.getKey();
                    if (name != null && key != null) {
                        nameToId.put(name, key);
                        idToName.put(key, name);
                        names.add(name);
                    }
                }
                Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
                adapter.setItems(names);   // one refresh instead of one per item
                renderRows();              // names arrived: show names instead of ids in the list
            }

            @Override public void onCancelled(@NonNull DatabaseError error) { showStatus(error.getMessage()); }
        };
    }

    private static String text(DataSnapshot item, String field) {
        String value = item.child(field).getValue(String.class);
        return value == null ? "" : value;
    }

    /** Turns stored ids into names and hands the list to the adapter, which diffs it. */
    private void renderRows() {
        List<Row> display = new ArrayList<>(rawRows.size());
        for (Row r : rawRows) {
            String proprietorName = proprietorNames.get(r.proprietor);
            String partyName = partyNames.get(r.party);
            display.add(new Row(r.id,
                    proprietorName != null ? proprietorName : r.proprietor,
                    partyName != null ? partyName : r.party,
                    r.date, r.amount, r.transactionRef, r.remark));
        }
        rowAdapter.submitList(display);

        if (!transactionsLoaded) return;
        if (display.isEmpty()) showStatus("No transactions yet");
        else status.setVisibility(View.GONE);
    }

    private void showStatus(String message) {
        status.setText(message);
        status.setVisibility(View.VISIBLE);
    }

    // ---------------------------------------------------------------- save / delete

    private void save() {
        tilProprietor.setError(null);
        tilParty.setError(null);
        tilAmount.setError(null);

        String proprietorId = proprietorIds.get(proprietor.getText().toString());
        String partyId = partyIds.get(party.getText().toString());
        String dateValue = date.getText() == null ? "" : date.getText().toString().trim();
        String amountText = amount.getText() == null ? "" : amount.getText().toString().trim();

        boolean valid = true;
        if (proprietorId == null) { tilProprietor.setError("Choose a proprietor"); valid = false; }
        if (partyId == null) { tilParty.setError("Choose a party"); valid = false; }
        if (dateValue.isEmpty()) { tilDate.setError("Pick a date"); valid = false; }

        double value = 0;
        if (amountText.isEmpty()) {
            tilAmount.setError("Enter an amount");
            valid = false;
        } else {
            try {
                value = Double.parseDouble(amountText);
                if (value <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                tilAmount.setError("Enter an amount greater than zero");
                valid = false;
            }
        }
        if (!valid) return;

        Map<String, Object> record = new HashMap<>();
        record.put("proprietor", proprietorId);
        record.put("party", partyId);
        record.put("paymentDate", dateValue);
        record.put("paymentAmount", value);
        record.put("transactionRef", backgroundTransactionRef == null ? "" : backgroundTransactionRef);
        record.put("smsBody", backgroundSmsBody == null ? "" : backgroundSmsBody);
        record.put("remark", remark.getText() == null ? "" : remark.getText().toString().trim());
        record.put("createdOn", isoFormat.format(new Date()));
        CompanyManager.attachAuditFields(record, true);

        saveButton.setEnabled(false); // stop double taps creating duplicate records
        transactionsRef.push().setValue(record).addOnCompleteListener(task -> {
            saveButton.setEnabled(true);
            Toast.makeText(this, task.isSuccessful() ? "Bank transaction saved" : "Could not save transaction",
                    Toast.LENGTH_SHORT).show();
            if (task.isSuccessful()) {
                amount.setText("");
                remark.setText("");
                backgroundTransactionRef = "";
                backgroundSmsBody = "";
                setFieldsReadOnly(false);
                formCard.setVisibility(View.GONE);
                addFab.setVisibility(View.VISIBLE);
            }
        });
    }

    private void confirmDelete(Row row) {
        new AlertDialog.Builder(this)
                .setMessage("Delete this transaction?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) ->
                        transactionsRef.child(row.id).updateChildren(CompanyManager.auditUpdate("isdeleted", 1)))
                .show();
    }

    // ---------------------------------------------------------------- date picker

    private void showDatePicker() {
        MaterialDatePicker.Builder<Long> builder = MaterialDatePicker.Builder.datePicker().setTitleText("Payment date");
        Long current = parseUtcDay(date.getText() == null ? "" : date.getText().toString().trim());
        if (current != null) builder.setSelection(current);
        MaterialDatePicker<Long> picker = builder.build();
        picker.addOnPositiveButtonClickListener(millis -> {
            date.setText(utcDayFormat.format(new Date(millis))); // the picker returns UTC midnight
            tilDate.setError(null);
        });
        picker.show(getSupportFragmentManager(), "bank_date");
    }

    private Long parseUtcDay(String value) {
        try {
            Date parsed = utcDayFormat.parse(value);
            return parsed == null ? null : parsed.getTime();
        } catch (ParseException e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- list

    private static final class Row {
        final String id, proprietor, party, date, transactionRef, remark;
        final double amount;

        Row(String id, String proprietor, String party, String date, double amount, String transactionRef, String remark) {
            this.id = id;
            this.proprietor = proprietor;
            this.party = party;
            this.date = date;
            this.amount = amount;
            this.transactionRef = transactionRef;
            this.remark = remark;
        }
    }

    private static final DiffUtil.ItemCallback<Row> DIFF = new DiffUtil.ItemCallback<Row>() {
        @Override public boolean areItemsTheSame(@NonNull Row a, @NonNull Row b) { return a.id.equals(b.id); }

        @Override public boolean areContentsTheSame(@NonNull Row a, @NonNull Row b) {
            return a.amount == b.amount
                    && Objects.equals(a.proprietor, b.proprietor)
                    && Objects.equals(a.party, b.party)
                    && Objects.equals(a.date, b.date)
                    && Objects.equals(a.transactionRef, b.transactionRef)
                    && Objects.equals(a.remark, b.remark);
        }
    };

    private final class RowAdapter extends ListAdapter<Row, RowAdapter.VH> {
        RowAdapter() { super(DIFF); }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_bank_transaction, parent, false);
            return new VH(view);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Row row = getItem(position);
            holder.party.setText(row.party);
            holder.proprietor.setText(row.proprietor);
            holder.amount.setText(amountFormat.format(row.amount));
            holder.date.setText(row.date);
            if (row.transactionRef.isEmpty()) {
                holder.ref.setVisibility(View.GONE);
            } else {
                holder.ref.setText("Ref: " + row.transactionRef);
                holder.ref.setVisibility(View.VISIBLE);
            }
            if (row.remark.isEmpty()) {
                holder.remark.setVisibility(View.GONE);
            } else {
                holder.remark.setText(row.remark);
                holder.remark.setVisibility(View.VISIBLE);
            }
        }

        final class VH extends RecyclerView.ViewHolder {
            final TextView party, proprietor, amount, date, ref, remark;

            VH(@NonNull View itemView) {
                super(itemView);
                party = itemView.findViewById(R.id.tv_bank_party);
                proprietor = itemView.findViewById(R.id.tv_bank_proprietor);
                amount = itemView.findViewById(R.id.tv_bank_amount);
                date = itemView.findViewById(R.id.tv_bank_date);
                ref = itemView.findViewById(R.id.tv_bank_ref);
                remark = itemView.findViewById(R.id.tv_bank_remark);
                ImageView delete = itemView.findViewById(R.id.btn_bank_delete);
                // Listener is set once per holder, not on every bind
                delete.setOnClickListener(v -> {
                    int position = getAdapterPosition();
                    if (position != RecyclerView.NO_POSITION) confirmDelete(getItem(position));
                });
            }
        }
    }

    /**
     * ArrayAdapter whose dropdown always lists every option.
     * The default filter hides everything except the current text once a value is selected.
     */
    private static final class NoFilterAdapter extends ArrayAdapter<String> {
        NoFilterAdapter(Context context) {
            super(context, android.R.layout.simple_dropdown_item_1line, new ArrayList<>());
        }

        void setItems(List<String> items) {
            setNotifyOnChange(false);
            clear();
            addAll(items);
            notifyDataSetChanged();
        }

        @NonNull @Override public Filter getFilter() {
            return new Filter() {
                @Override protected FilterResults performFiltering(CharSequence constraint) {
                    FilterResults results = new FilterResults();
                    results.count = getCount();
                    return results;
                }

                @Override protected void publishResults(CharSequence constraint, FilterResults results) {
                    notifyDataSetChanged();
                }
            };
        }
    }
}
