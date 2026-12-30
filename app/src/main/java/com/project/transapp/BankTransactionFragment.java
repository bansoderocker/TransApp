package com.project.transapp;

import android.content.Context;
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
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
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

public class BankTransactionFragment extends Fragment {

    private DatabaseReference transactionsRef, proprietorRef, partyRef;
    private Query transactionsQuery;
    private ValueEventListener transactionsListener, proprietorListener, partyListener;

    private final Map<String, String> proprietorIds = new LinkedHashMap<>(), partyIds = new LinkedHashMap<>();
    private final Map<String, String> proprietorNames = new HashMap<>(), partyNames = new HashMap<>();

    private final List<Row> rawRows = new ArrayList<>();
    private boolean transactionsLoaded = false;
    private String editingKey = null;

    private final SimpleDateFormat dayFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat utcDayFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
    private final DecimalFormat amountFormat = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));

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
    private Chip partyFilterChip;
    private String selectedPartyFilterId;
    private String selectedPartyFilterName;
    private LoadingSkeleton.Controller loadingSkeleton;

    // Background SMS Data (not shown to user)
    private String backgroundTransactionRef = "";
    private String backgroundSmsBody = "";
    private String backgroundSmsId = "";
    private String pendingProprietorId = null;
    private String pendingPartyId = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.activity_bank_transaction, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TimeZone utc = TimeZone.getTimeZone("UTC");
        utcDayFormat.setTimeZone(utc);
        isoFormat.setTimeZone(utc);

        FirebaseDatabase db = FirebaseDatabase.getInstance();
        transactionsRef = CompanyManager.getInstance().getCompanyReference("wallet/BankTransaction");
        transactionsQuery = transactionsRef;
        proprietorRef = CompanyManager.getInstance().getCompanyReference("proprietor");
        partyRef = CompanyManager.getInstance().getCompanyReference("party");

        proprietor = view.findViewById(R.id.bank_proprietor);
        party = view.findViewById(R.id.bank_party);
        date = view.findViewById(R.id.bank_date);
        amount = view.findViewById(R.id.bank_amount);
        remark = view.findViewById(R.id.bank_remark);
        status = view.findViewById(R.id.bank_status);
        partyFilterChip = view.findViewById(R.id.bank_party_filter);
        partyFilterChip.setOnCloseIconClickListener(v -> clearPartyFilter());
        list = view.findViewById(R.id.bank_list);
        saveButton = view.findViewById(R.id.bank_save);
        formCard = view.findViewById(R.id.bank_form_card);
        addFab = view.findViewById(R.id.fab_add_bank_transaction);
        formCard.setVisibility(View.GONE);

        addFab.setOnClickListener(v -> {
            editingKey = null;
            if (saveButton != null) saveButton.setText("Save transaction");
            backgroundTransactionRef = "";
            backgroundSmsBody = "";
            proprietor.setText("", false); party.setText("", false);
            date.setText(dayFormat.format(new Date())); amount.setText("");
            remark.setText("");
            setFieldsReadOnly(false);
            formCard.setVisibility(View.VISIBLE); addFab.setVisibility(View.GONE);
        });

        View closeBtn = view.findViewById(R.id.bank_close);
        if (closeBtn != null) {
            closeBtn.setOnClickListener(v -> {
                editingKey = null;
                backgroundTransactionRef = "";
                backgroundSmsBody = "";
                if (saveButton != null) saveButton.setText("Save transaction");
                setFieldsReadOnly(false);
                formCard.setVisibility(View.GONE);
                addFab.setVisibility(View.VISIBLE);
            });
        }

        tilProprietor = view.findViewById(R.id.til_proprietor);
        tilParty = view.findViewById(R.id.til_party);
        tilDate = view.findViewById(R.id.til_date);
        tilAmount = view.findViewById(R.id.til_amount);

        rowAdapter = new RowAdapter();
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setHasFixedSize(true);
        list.setAdapter(rowAdapter);
        loadingSkeleton = LoadingSkeleton.wrap(list);

        proprietorAdapter = new NoFilterAdapter(requireContext());
        partyAdapter = new NoFilterAdapter(requireContext(), true);
        proprietor.setAdapter(proprietorAdapter);
        party.setAdapter(partyAdapter);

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
                    String mappedSmsId = text(item, "mappedSmsId");
                    loaded.add(new Row(key,
                            text(item, "proprietor"), text(item, "party"), text(item, "paymentDate"),
                            paid == null ? 0d : paid, refVal, mappedSmsId, text(item, "remark")));
                }
                Collections.reverse(loaded);
                rawRows.clear();
                rawRows.addAll(loaded);
                transactionsLoaded = true;
                renderRows();
                loadingSkeleton.hide();
            }

            @Override public void onCancelled(@NonNull DatabaseError error) { showStatus(error.getMessage()); loadingSkeleton.hide(); }
        };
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

    public void prefillForm(String dateVal, String amountVal, String transactionRefVal, String smsBodyVal) {
        prefillForm(dateVal, amountVal, transactionRefVal, smsBodyVal, "", null);
    }

    public void prefillForm(String dateVal, String amountVal, String transactionRefVal, String smsBodyVal,
                            String smsIdVal, String transactionKey) {
        prefillForm(dateVal, amountVal, transactionRefVal, smsBodyVal, smsIdVal, transactionKey,
                null, null, "");
    }

    public void prefillForm(String dateVal, String amountVal, String transactionRefVal, String smsBodyVal,
                            String smsIdVal, String transactionKey, String proprietorId, String partyId,
                            String remarkVal) {
        if (formCard != null && addFab != null) {
            formCard.setVisibility(View.VISIBLE);
            addFab.setVisibility(View.GONE);

            if (date != null && dateVal != null && !dateVal.trim().isEmpty()) {
                date.setText(dateVal.trim());
            }
            if (amount != null && amountVal != null && !amountVal.trim().isEmpty()) {
                amount.setText(amountVal.trim());
            }

            backgroundTransactionRef = transactionRefVal != null ? transactionRefVal.trim() : "";
            backgroundSmsBody = smsBodyVal != null ? smsBodyVal.trim() : "";
            backgroundSmsId = smsIdVal != null ? smsIdVal.trim() : "";
            editingKey = transactionKey != null && !transactionKey.trim().isEmpty()
                    ? transactionKey.trim() : null;
            pendingProprietorId = proprietorId;
            pendingPartyId = partyId;
            if (saveButton != null) {
                saveButton.setText(editingKey == null ? "Save transaction" : "Update transaction");
            }

            if (remark != null) {
                remark.setText(remarkVal != null ? remarkVal : "");
            }
            applyPendingPartySelections();
            setFieldsReadOnly(true);

            if (proprietor != null) {
                proprietor.requestFocus();
            }
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        if (proprietorRef != null && proprietorListener != null) proprietorRef.addValueEventListener(proprietorListener);
        if (partyRef != null && partyListener != null) partyRef.addValueEventListener(partyListener);
        if (transactionsQuery != null && transactionsListener != null) transactionsQuery.addValueEventListener(transactionsListener);
    }

    @Override
    public void onStop() {
        if (proprietorRef != null && proprietorListener != null) proprietorRef.removeEventListener(proprietorListener);
        if (partyRef != null && partyListener != null) partyRef.removeEventListener(partyListener);
        if (transactionsQuery != null && transactionsListener != null) transactionsQuery.removeEventListener(transactionsListener);
        super.onStop();
    }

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
                adapter.setItems(names);
                applyPendingPartySelections();
                renderRows();
            }

            @Override public void onCancelled(@NonNull DatabaseError error) { showStatus(error.getMessage()); }
        };
    }

    private void applyPendingPartySelections() {
        if (pendingProprietorId != null) {
            String name = proprietorNames.get(pendingProprietorId);
            if (name != null && proprietor != null) {
                proprietor.setText(name, false);
                pendingProprietorId = null;
            }
        }
        if (pendingPartyId != null) {
            String name = partyNames.get(pendingPartyId);
            if (name != null && party != null) {
                party.setText(name, false);
                pendingPartyId = null;
            }
        }
    }

    private static String text(DataSnapshot item, String field) {
        String value = item.child(field).getValue(String.class);
        return value == null ? "" : value;
    }

    private void renderRows() {
        List<Row> display = new ArrayList<>(rawRows.size());
        for (Row r : rawRows) {
            if (selectedPartyFilterId != null && !selectedPartyFilterId.equals(r.party)) continue;
            String proprietorName = proprietorNames.get(r.proprietor);
            String partyName = partyNames.get(r.party);
            display.add(new Row(r.id,
                    proprietorName != null ? proprietorName : "Not found",
                    partyName != null ? partyName : "Not found",
                    r.date, r.amount, r.transactionRef, r.mappedSmsId, r.remark));
        }
        if (rowAdapter != null) rowAdapter.submitList(display);

        if (!transactionsLoaded) return;
        if (display.isEmpty()) showStatus(selectedPartyFilterId == null
                ? "No transactions yet" : "No transactions for " + selectedPartyFilterName);
        else if (status != null) status.setVisibility(View.GONE);
    }

    private void filterTransactionsForParty(String transactionKey) {
        for (Row transaction : rawRows) {
            if (!transaction.id.equals(transactionKey)) continue;
            if (transaction.party == null || transaction.party.isEmpty()) return;
            selectedPartyFilterId = transaction.party;
            selectedPartyFilterName = partyNames.get(transaction.party);
            if (selectedPartyFilterName == null) selectedPartyFilterName = "Not found";
            partyFilterChip.setText("Party: " + selectedPartyFilterName);
            partyFilterChip.setVisibility(View.VISIBLE);
            renderRows();
            return;
        }
    }

    private void clearPartyFilter() {
        selectedPartyFilterId = null;
        selectedPartyFilterName = null;
        partyFilterChip.setVisibility(View.GONE);
        renderRows();
    }

    private void showStatus(String message) {
        if (status != null) {
            status.setText(message);
            status.setVisibility(View.VISIBLE);
        }
    }

    private void editTransaction(Row row) {
        editingKey = row.id;
        if (proprietor != null) proprietor.setText(row.proprietor, false);
        if (party != null) party.setText(row.party, false);
        if (date != null) date.setText(row.date);
        if (amount != null) amount.setText(row.amount > 0 ? String.format(Locale.US, "%.2f", row.amount) : "");
        backgroundTransactionRef = row.transactionRef;
        backgroundSmsId = row.mappedSmsId;
        if (remark != null) remark.setText(row.remark);
        if (saveButton != null) saveButton.setText("Update transaction");
        setFieldsReadOnly(false);
        if (formCard != null) formCard.setVisibility(View.VISIBLE);
        if (addFab != null) addFab.setVisibility(View.GONE);
    }

    public void resetForm() {
        editingKey = null;
        backgroundSmsId = "";
        backgroundTransactionRef = "";
        backgroundSmsBody = "";
        if (proprietor != null) proprietor.setText("", false);
        if (party != null) party.setText("", false);
        if (date != null) date.setText(dayFormat.format(new Date()));
        if (amount != null) amount.setText("");
        if (remark != null) remark.setText("");
        if (saveButton != null) saveButton.setText("Save transaction");
        setFieldsReadOnly(false);
        if (formCard != null) formCard.setVisibility(View.GONE);
        if (addFab != null) addFab.setVisibility(View.VISIBLE);
        if (tilProprietor != null) tilProprietor.setError(null);
        if (tilParty != null) tilParty.setError(null);
        if (tilDate != null) tilDate.setError(null);
        if (tilAmount != null) tilAmount.setError(null);
    }

    private void clearForm() {
        resetForm();
    }

    private Row findDuplicateRow(String smsId, String txRef) {
        if (smsId != null && !smsId.trim().isEmpty()) {
            for (Row r : rawRows) {
                if (smsId.equals(r.mappedSmsId)) return r;
            }
        }
        if (txRef != null && !txRef.trim().isEmpty()) {
            for (Row r : rawRows) {
                if (txRef.equalsIgnoreCase(r.transactionRef)) return r;
            }
        }
        return null;
    }

    private void save() {
        if (tilProprietor != null) tilProprietor.setError(null);
        if (tilParty != null) tilParty.setError(null);
        if (tilAmount != null) tilAmount.setError(null);

        String proprietorId = proprietorIds.get(proprietor.getText().toString().trim());
        String partyName = normalizePartyName(party.getText() == null ? "" : party.getText().toString());
        String partyId = findPartyId(partyName);
        String dateValue = date.getText() == null ? "" : date.getText().toString().trim();
        String amountText = amount.getText() == null ? "" : amount.getText().toString().trim();

        boolean valid = true;
        if (proprietorId == null) { if (tilProprietor != null) tilProprietor.setError("Choose a proprietor"); valid = false; }
        if (partyName.isEmpty()) { if (tilParty != null) tilParty.setError("Enter a party"); valid = false; }
        if (dateValue.isEmpty()) { if (tilDate != null) tilDate.setError("Pick a date"); valid = false; }

        double value = 0;
        if (amountText.isEmpty()) {
            if (tilAmount != null) tilAmount.setError("Enter an amount");
            valid = false;
        } else {
            try {
                value = Double.parseDouble(amountText);
                if (value <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                if (tilAmount != null) tilAmount.setError("Enter an amount greater than zero");
                valid = false;
            }
        }
        if (!valid) return;

        if (partyId == null) {
            if (editingKey == null) {
                Row duplicate = findDuplicateRow(backgroundSmsId, backgroundTransactionRef);
                if (duplicate != null) {
                    String existingParty = partyNames.get(duplicate.party);
                    if (existingParty == null) existingParty = "Not found";
                    Toast.makeText(requireContext(), "Duplicate not allowed! This SMS is already added to Bank Transactions for " + existingParty + ".", Toast.LENGTH_LONG).show();
                    return;
                }
            }
            createPartyAndContinue(partyName);
            return;
        }
        party.setText(partyNames.get(partyId), false);

        Map<String, Object> record = new HashMap<>();
        record.put("proprietor", proprietorId);
        record.put("party", partyId);
        record.put("paymentDate", dateValue);
        record.put("paymentAmount", value);
        record.put("transactionRef", backgroundTransactionRef == null ? "" : backgroundTransactionRef);
        record.put("mappedSmsId", backgroundSmsId == null ? "" : backgroundSmsId);
        record.put("smsBody", backgroundSmsBody == null ? "" : backgroundSmsBody);
        record.put("remark", remark.getText() == null ? "" : remark.getText().toString().trim());

        if (saveButton != null) saveButton.setEnabled(false);

        if (editingKey == null) {
            Row duplicate = findDuplicateRow(backgroundSmsId, backgroundTransactionRef);
            if (duplicate != null) {
                if (saveButton != null) saveButton.setEnabled(true);
                String duplicatePartyName = partyNames.get(duplicate.party);
                if (duplicatePartyName == null) duplicatePartyName = "Not found";
                Toast.makeText(requireContext(), "Duplicate not allowed! This SMS is already added to Bank Transactions for " + duplicatePartyName + ".", Toast.LENGTH_LONG).show();
                return;
            }

            record.put("createdOn", isoFormat.format(new Date()));
            CompanyManager.attachAuditFields(record, true);
            transactionsRef.push().setValue(record).addOnCompleteListener(task -> {
                if (saveButton != null) saveButton.setEnabled(true);
                Toast.makeText(requireContext(), task.isSuccessful() ? "Bank transaction saved" : "Could not save transaction",
                        Toast.LENGTH_SHORT).show();
                if (task.isSuccessful()) {
                    clearForm();
                    formCard.setVisibility(View.GONE);
                    addFab.setVisibility(View.VISIBLE);
                }
            });
        } else {
            CompanyManager.attachAuditFields(record, false);
            transactionsRef.child(editingKey).updateChildren(record).addOnCompleteListener(task -> {
                if (saveButton != null) saveButton.setEnabled(true);
                Toast.makeText(requireContext(), task.isSuccessful() ? "Bank transaction updated" : "Could not update transaction",
                        Toast.LENGTH_SHORT).show();
                if (task.isSuccessful()) {
                    clearForm();
                    formCard.setVisibility(View.GONE);
                    addFab.setVisibility(View.VISIBLE);
                }
            });
        }
    }

    private String normalizePartyName(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    private String findPartyId(String partyName) {
        String exactId = partyIds.get(partyName);
        if (exactId != null) return exactId;
        for (Map.Entry<String, String> entry : partyIds.entrySet()) {
            if (normalizePartyName(entry.getKey()).equalsIgnoreCase(partyName)) return entry.getValue();
        }
        return null;
    }

    private void createPartyAndContinue(String partyName) {
        DatabaseReference newPartyRef = partyRef.push();
        String key = newPartyRef.getKey();
        if (key == null) {
            Toast.makeText(requireContext(), "Could not create party", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> newParty = new HashMap<>();
        newParty.put("key", key);
        newParty.put("partyName", partyName);
        newParty.put("pageNumber", "");
        newParty.put("remark", "");
        newParty.put("createdOn", isoFormat.format(new Date()));
        CompanyManager.attachAuditFields(newParty, true);
        if (saveButton != null) saveButton.setEnabled(false);
        newPartyRef.setValue(newParty).addOnCompleteListener(task -> {
            if (saveButton != null) saveButton.setEnabled(true);
            if (!task.isSuccessful()) {
                Toast.makeText(requireContext(), "Could not create party", Toast.LENGTH_SHORT).show();
                return;
            }
            partyNames.put(key, partyName);
            partyIds.put(partyName, key);
            List<String> names = new ArrayList<>(partyIds.keySet());
            Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
            partyAdapter.setItems(names);
            party.setText(partyName, false);
            save();
        });
    }

    private void confirmDelete(Row row) {
        new AlertDialog.Builder(requireContext())
                .setMessage("Delete this transaction?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) ->
                        transactionsRef.child(row.id).updateChildren(CompanyManager.auditUpdate("isdeleted", 1)))
                .show();
    }

    private void showDatePicker() {
        MaterialDatePicker.Builder<Long> builder = MaterialDatePicker.Builder.datePicker().setTitleText("Payment date");
        Long current = parseUtcDay(date.getText() == null ? "" : date.getText().toString().trim());
        if (current != null) builder.setSelection(current);
        MaterialDatePicker<Long> picker = builder.build();
        picker.addOnPositiveButtonClickListener(millis -> {
            if (date != null) date.setText(utcDayFormat.format(new Date(millis)));
            if (tilDate != null) tilDate.setError(null);
        });
        picker.show(getChildFragmentManager(), "bank_date");
    }

    private Long parseUtcDay(String value) {
        try {
            Date parsed = utcDayFormat.parse(value);
            return parsed == null ? null : parsed.getTime();
        } catch (ParseException e) {
            return null;
        }
    }

    private static final class Row {
        final String id, proprietor, party, date, transactionRef, mappedSmsId, remark;
        final double amount;

        Row(String id, String proprietor, String party, String date, double amount, String transactionRef, String mappedSmsId, String remark) {
            this.id = id;
            this.proprietor = proprietor;
            this.party = party;
            this.date = date;
            this.amount = amount;
            this.transactionRef = transactionRef;
            this.mappedSmsId = mappedSmsId;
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
                    && Objects.equals(a.mappedSmsId, b.mappedSmsId)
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
            int normalColor = androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.text_primary);
            holder.party.setTextColor("Not found".equals(row.party) ? android.graphics.Color.RED : normalColor);
            holder.proprietor.setTextColor("Not found".equals(row.proprietor) ? android.graphics.Color.RED : normalColor);
            holder.party.setOnClickListener("Not found".equals(row.party)
                    ? null : v -> filterTransactionsForParty(row.id));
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
                ImageView edit = itemView.findViewById(R.id.btn_bank_edit);
                if (edit != null) {
                    edit.setOnClickListener(v -> {
                        int position = getAdapterPosition();
                        if (position != RecyclerView.NO_POSITION) editTransaction(getItem(position));
                    });
                }
                ImageView delete = itemView.findViewById(R.id.btn_bank_delete);
                delete.setOnClickListener(v -> {
                    int position = getAdapterPosition();
                    if (position != RecyclerView.NO_POSITION) confirmDelete(getItem(position));
                });
            }
        }
    }

    private static final class NoFilterAdapter extends ArrayAdapter<String> {
        private final boolean searchable;
        private final List<String> allItems = new ArrayList<>();

        NoFilterAdapter(Context context) {
            this(context, false);
        }

        NoFilterAdapter(Context context, boolean searchable) {
            super(context, android.R.layout.simple_dropdown_item_1line, new ArrayList<>());
            this.searchable = searchable;
        }

        void setItems(List<String> items) {
            allItems.clear();
            allItems.addAll(items);
            setNotifyOnChange(false);
            clear();
            addAll(allItems);
            notifyDataSetChanged();
        }

        @NonNull @Override public Filter getFilter() {
            return new Filter() {
                @Override protected FilterResults performFiltering(CharSequence constraint) {
                    FilterResults results = new FilterResults();
                    List<String> matches = new ArrayList<>();
                    String query = constraint == null ? "" : constraint.toString().trim().toLowerCase(Locale.US);
                    for (String item : allItems) {
                        if (!searchable || query.isEmpty() || item.toLowerCase(Locale.US).contains(query)) {
                            matches.add(item);
                        }
                    }
                    results.values = matches;
                    results.count = matches.size();
                    return results;
                }

                @Override protected void publishResults(CharSequence constraint, FilterResults results) {
                    clear();
                    if (results.values != null) {
                        //noinspection unchecked
                        addAll((List<String>) results.values);
                    }
                    notifyDataSetChanged();
                }
            };
        }
    }
}
