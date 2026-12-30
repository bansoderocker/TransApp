package com.project.transapp;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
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
import com.project.transapp.Adapter.ProprietorAdapter;
import com.project.transapp.Model.Proprietor;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class ProprietorActivity extends AppCompatActivity {
    private TextInputEditText etProprietorName, etContactNumber, etAddress;
    private TextView tv_Key;
    private MaterialButton btnSubmit;
    private MaterialCardView formCard;
    private FloatingActionButton addFab;
    private RecyclerView recyclerView;
    private LoadingSkeleton.Controller loadingSkeleton;
    private DatabaseReference databaseReference;
    private ProprietorAdapter adapter;
    private List<Proprietor> proprietorList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_propriter);
        SystemBarInsets.apply(this);
        CompanyManager.getInstance().showCompanyBanner(this);

        // Initialize Views
        tv_Key = findViewById(R.id.tv_key);
        etProprietorName = findViewById(R.id.et_proprietor_name);
        etContactNumber = findViewById(R.id.et_contact_number);
        etAddress = findViewById(R.id.et_address);
        btnSubmit = findViewById(R.id.btn_submit_proprietor);
        formCard = findViewById(R.id.proprietor_form_card);
        addFab = findViewById(R.id.fab_add_proprietor);
        formCard.setVisibility(View.GONE);
        addFab.setOnClickListener(v -> {
            clearForm();
            formCard.setVisibility(View.VISIBLE);
            addFab.setVisibility(View.GONE);
            etProprietorName.requestFocus();
        });

        databaseReference = CompanyManager.getInstance().getCompanyReference("proprietor");
        recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // Button Click Listener
        btnSubmit.setOnClickListener(new View.OnClickListener() {
            @SuppressLint("SetTextI18n")
            @Override
            public void onClick(View v) {
                String proprietorName = etProprietorName.getText().toString().trim();
                String contactNumber = etContactNumber.getText().toString().trim();
                String address = etAddress.getText().toString().trim();
                String existingKey = Objects.requireNonNull(tv_Key.getText()).toString().trim();

                if (proprietorName.isEmpty() || contactNumber.isEmpty()) {
                    Toast.makeText(ProprietorActivity.this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                    if(proprietorName.isEmpty() ){
                        etProprietorName.setError("Please enter Proprietor Name");
                    }
                    if(contactNumber.isEmpty()){
                        etContactNumber.setError("Please enter Contact Number");
                    }
                } else {
                    String key = "proprietor-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
                    String createdOn = new SimpleDateFormat("MM/dd/yyyy HH:mm:ss", Locale.getDefault()).format(new Date());

                    if (!existingKey.isEmpty()) key = existingKey;

                    // Create Proprietor Object
                    Map<String, Object> proprietor = new HashMap<>();
                    proprietor.put("key", key);
                    proprietor.put("proprietorName", proprietorName);
                    proprietor.put("contactNumber", contactNumber);
                    proprietor.put("address", address);
                    if (existingKey.isEmpty()) proprietor.put("createdOn", createdOn);
                    CompanyManager.attachAuditFields(proprietor, existingKey.isEmpty());
                    databaseReference.child(key).updateChildren(proprietor).addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(ProprietorActivity.this, "Proprietor Added Successfully!", Toast.LENGTH_SHORT).show();
                            etProprietorName.setText("");
                            etContactNumber.setText("");
                            etAddress.setText("");
                            tv_Key.setText("");
                            btnSubmit.setText("ADD PROPRIETOR");
                            formCard.setVisibility(View.GONE);
                            addFab.setVisibility(View.VISIBLE);
                        } else {
                            Toast.makeText(ProprietorActivity.this, "Failed to add proprietor", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
        });

        proprietorList = new ArrayList<>();
        // Inflate MaterialCardView rows with the activity's themed context.
        adapter = new ProprietorAdapter(this, proprietorList, position -> onEdit(position), this::onDelete);
        recyclerView.setAdapter(adapter);
        loadingSkeleton = LoadingSkeleton.wrap(recyclerView);

        // Fetch data from Firebase and sort
        CompanyManager.getInstance().addTrackedListener(databaseReference, new ValueEventListener() {
            @SuppressLint("NotifyDataSetChanged")
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                proprietorList.clear();
                List<Proprietor> tempProprietorList = new ArrayList<>();
                for (DataSnapshot dataSnapshot : snapshot.getChildren()) {
                    Proprietor proprietor = dataSnapshot.getValue(Proprietor.class);
                    if (proprietor != null) {
                        if (proprietor.getKey() == null || proprietor.getKey().trim().isEmpty()) {
                            proprietor.setKey(dataSnapshot.getKey());
                        }
                        Long deleted = dataSnapshot.child("isdelete").getValue(Long.class);
                        if (deleted == null || deleted != 1L) tempProprietorList.add(proprietor);
                    }
                }

                // Sort by created date (if needed)
                Collections.sort(tempProprietorList, new Comparator<Proprietor>() {
                    @Override
                    public int compare(Proprietor p1, Proprietor p2) {
                        return p1.getCreatedOn().compareTo(p2.getCreatedOn());
                    }
                });

                proprietorList.addAll(tempProprietorList);
                adapter.notifyDataSetChanged();
                loadingSkeleton.hide();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                loadingSkeleton.hide();
                Log.e("FirebaseError", "Data fetch cancelled", error.toException());
            }
        });
    }

    @Override protected void onDestroy() {
        CompanyManager.getInstance().removeTrackedListeners(databaseReference);
        super.onDestroy();
    }


    @SuppressLint("SetTextI18n")
    private void onEdit(int position) {
        Proprietor obj = proprietorList.get(position);

        tv_Key.setText(obj.getKey());
        etProprietorName.setText(obj.getProprietorName());
        etContactNumber.setText(obj.getContactNumber());
        etAddress.setText(obj.getAddress());

        btnSubmit.setText("UPDATE PROPRIETOR");
        formCard.setVisibility(View.VISIBLE);
        addFab.setVisibility(View.GONE);
    }

    private void clearForm() {
        etProprietorName.setText("");
        etContactNumber.setText("");
        etAddress.setText("");
        tv_Key.setText("");
        btnSubmit.setText("ADD PROPRIETOR");
    }

    private void onDelete(int position) {
        if (position < 0 || position >= proprietorList.size()) return;
        Proprietor proprietor = proprietorList.get(position);
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Delete proprietor")
                .setMessage("Delete " + proprietor.getProprietorName() + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    String key = proprietor.getKey();
                    if (key == null || key.trim().isEmpty()) {
                        Toast.makeText(this, "Cannot delete: proprietor key is missing", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    databaseReference.child(key).updateChildren(CompanyManager.auditUpdate("isdelete", 1)).addOnCompleteListener(task -> {
                        Toast.makeText(this, task.isSuccessful() ? "Proprietor deleted" : "Failed to delete proprietor", Toast.LENGTH_SHORT).show();
                    });
                }).show();
    }
}
