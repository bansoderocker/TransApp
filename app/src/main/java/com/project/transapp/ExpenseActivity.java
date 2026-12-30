package com.project.transapp;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.project.transapp.Adapter.ExpenseTypeAdapter;
import com.project.transapp.Model.ExpenseType;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class ExpenseActivity extends AppCompatActivity {
    private TextInputEditText etExpenseName;
    private TextView tv_key;
    private MaterialButton btnSubmit;
    private RecyclerView recyclerView;
    private ExpenseTypeAdapter adapter;
    private List<ExpenseType> expenseTypeList;
    private DatabaseReference databaseReference;
    private String selectedKey = null; // Track if editing an item
    private  Spinner spinnerExpenseType;
    private MaterialCardView formCard;
    private FloatingActionButton addFab;
    private LoadingSkeleton.Controller loadingSkeleton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_expense);
        SystemBarInsets.apply(this);
        CompanyManager.getInstance().showCompanyBanner(this);

        etExpenseName = findViewById(R.id.et_Expense_name);
        btnSubmit = findViewById(R.id.btn_submit_party);
        recyclerView = findViewById(R.id.recyclerView);
        formCard = findViewById(R.id.expense_form_card);
        addFab = findViewById(R.id.fab_add_expense);
        formCard.setVisibility(android.view.View.GONE);
        addFab.setOnClickListener(v -> { clearForm(); formCard.setVisibility(android.view.View.VISIBLE); addFab.setVisibility(android.view.View.GONE); });

        spinnerExpenseType = findViewById(R.id.spinnerExpenseType);

// Define Expense Types
        String[] expenseTypes = {"Select Type", "Credit", "Debit"};

// Create ArrayAdapter
        ArrayAdapter<String> adapter_dd = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, expenseTypes);

// Attach Adapter to Spinner
        spinnerExpenseType.setAdapter(adapter_dd);


        databaseReference = CompanyManager.getInstance().getCompanyReference("expenseType");
        expenseTypeList = new ArrayList<>();
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ExpenseTypeAdapter(this, expenseTypeList, position -> editExpenseType(position));
        recyclerView.setAdapter(adapter);
        loadingSkeleton = LoadingSkeleton.wrap(recyclerView);

        loadExpenseTypes();

        btnSubmit.setOnClickListener(v -> {
            String name = etExpenseName.getText().toString().trim();
            String type = spinnerExpenseType.getSelectedItem().toString();


            if (TextUtils.isEmpty(name) || TextUtils.isEmpty(type) || type.equals("Select Type")) {
                Toast.makeText(this, "Please enter all fields", Toast.LENGTH_SHORT).show();
                if (name.isEmpty()) {
                    etExpenseName.setError("Please enter name");
                }
                if (type.equals("Select Type"))
                    Toast.makeText(this, "Please Select Type", Toast.LENGTH_SHORT).show();
                else
                    Toast.makeText(this, "Please enter all fields", Toast.LENGTH_SHORT).show();

                return;
            }
            String createdOn = new SimpleDateFormat("MM/dd/yyyy HH:mm:ss", Locale.getDefault()).format(new Date());

            if (selectedKey == null) {
                addExpenseType(name, type, createdOn);
            } else {
                updateExpenseType(selectedKey, name, type, createdOn);
            }

        });
    }

    private void addExpenseType(String name, String type, String createdOn) {
        String key = databaseReference.push().getKey();
        if (key != null) {
            Map<String, Object> fields = new HashMap<>();
            fields.put("key", key); fields.put("Key", key);
            fields.put("text", name); fields.put("Text", name);
            fields.put("type", type); fields.put("Type", type);
            fields.put("createdOn", createdOn); fields.put("CreatedOn", createdOn);
            CompanyManager.attachAuditFields(fields, true);
            databaseReference.child(key).updateChildren(fields).addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    Toast.makeText(this, "Expense added", Toast.LENGTH_SHORT).show();
                    etExpenseName.setText("");
                    spinnerExpenseType.setSelection(0);
                    formCard.setVisibility(android.view.View.GONE); addFab.setVisibility(android.view.View.VISIBLE);
                    //etExpenseType.setText("");
                }
            });
        }
    }

    private void updateExpenseType(String key, String name, String type, String createdOn) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("text", name); fields.put("Text", name);
        fields.put("type", type); fields.put("Type", type);
        CompanyManager.attachAuditFields(fields, false);
        databaseReference.child(key).updateChildren(fields).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Toast.makeText(this, "Expense updated", Toast.LENGTH_SHORT).show();
                selectedKey = null;
                etExpenseName.setText("");
                spinnerExpenseType.setSelection(0);
                btnSubmit.setText("Add Expense");
                formCard.setVisibility(android.view.View.GONE); addFab.setVisibility(android.view.View.VISIBLE);
            }
        });
    }

    private void loadExpenseTypes() {
        CompanyManager.getInstance().addTrackedListener(databaseReference, new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                expenseTypeList.clear();
                for (DataSnapshot data : snapshot.getChildren()) {
                    ExpenseType expenseType = data.getValue(ExpenseType.class);
                    if (expenseType != null) {
                        if (expenseType.getKey() == null || expenseType.getKey().trim().isEmpty()) {
                            expenseType.setKey(data.getKey());
                        }
                        expenseTypeList.add(expenseType);
                    }
                }
                adapter.notifyDataSetChanged();
                loadingSkeleton.hide();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                loadingSkeleton.hide();
                Toast.makeText(ExpenseActivity.this, "Failed to load data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override protected void onDestroy() {
        CompanyManager.getInstance().removeTrackedListeners(databaseReference);
        super.onDestroy();
    }

    private void editExpenseType(int position) {
        ExpenseType expenseType = expenseTypeList.get(position);
        etExpenseName.setText(expenseType.getText());
        spinnerExpenseType.setSelection(Objects.equals(expenseType.getType(), "Credit") ? 1 : 2);
        //   etExpenseType.setText(expenseType.getType());
        selectedKey = expenseType.getKey();
        btnSubmit.setText("Update Expense");
        formCard.setVisibility(android.view.View.VISIBLE); addFab.setVisibility(android.view.View.GONE);
    }

    private void clearForm() { selectedKey = null; etExpenseName.setText(""); spinnerExpenseType.setSelection(0); btnSubmit.setText("Add Expense"); }
}
