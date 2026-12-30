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
import com.project.transapp.Adapter.PartyAdapter;
import com.project.transapp.Model.Party;

import java.util.HashMap;
import java.util.Map;
import com.project.transapp.Model.Truck;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class PartyActivity extends AppCompatActivity {
    private TextInputEditText etPartyName, etPageNumber, etRemark;
    private TextView tv_Key;

    private MaterialButton btnSubmit, btnClear;
    private MaterialCardView formCard;
    private FloatingActionButton addFab;
    private RecyclerView recyclerView;
    private LoadingSkeleton.Controller loadingSkeleton;
    private DatabaseReference databaseReference;
    private PartyAdapter adapter;

    private List<Party> partyList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_party);
        SystemBarInsets.apply(this);
        CompanyManager.getInstance().showCompanyBanner(this);

        // Initialize Views
        tv_Key = findViewById(R.id.tv_key);
        etPartyName = findViewById(R.id.et_party_name);
        etPageNumber = findViewById(R.id.et_page_number);
        etRemark = findViewById(R.id.et_remark);
        btnSubmit = findViewById(R.id.btn_submit_party);
        btnClear = findViewById(R.id.btn_clear_party);
        formCard = findViewById(R.id.party_form_card);
        addFab = findViewById(R.id.fab_add_party);
        formCard.setVisibility(View.GONE);
        addFab.setOnClickListener(v -> {
            clearForm();
            formCard.setVisibility(View.VISIBLE);
            addFab.setVisibility(View.GONE);
        });

        btnClear.setOnClickListener(v -> clearForm());

        CompanyManager.getInstance().init(this);
        databaseReference = CompanyManager.getInstance().getCompanyReference("party");
        recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // Button Click Listener
        btnSubmit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String partyName = etPartyName.getText().toString().trim();
                String pageNumber = etPageNumber.getText().toString().trim();
                String remark = etRemark.getText().toString().trim();
                String existingKey = Objects.requireNonNull(tv_Key.getText()).toString().trim();

                if (partyName.isEmpty() || pageNumber.isEmpty()) {
                    Toast.makeText(PartyActivity.this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                } else {

                    String key = "party-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
                    String createdOn = new SimpleDateFormat("MM/dd/yyyy HH:mm:ss", Locale.getDefault()).format(new Date());
                    boolean isNew = existingKey.isEmpty();
                    if (!isNew) key = existingKey;

                    Map<String, Object> partyMap = new HashMap<>();
                    partyMap.put("key", key);
                    partyMap.put("partyName", partyName);
                    partyMap.put("pageNumber", pageNumber);
                    partyMap.put("remark", remark);
                    partyMap.put("createdOn", createdOn);
                    CompanyManager.attachAuditFields(partyMap, isNew);

                    // Insert into Firebase
                    databaseReference.child(key).setValue(partyMap).addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(PartyActivity.this, "Party Added Successfully!", Toast.LENGTH_SHORT).show();
                            etPartyName.setText("");
                            etPageNumber.setText("");
                            etRemark.setText("");
                            tv_Key.setText("");
                            formCard.setVisibility(View.GONE);
                            addFab.setVisibility(View.VISIBLE);
                        } else {
                            Toast.makeText(PartyActivity.this, "Failed to add party", Toast.LENGTH_SHORT).show();
                        }
                    });

                    // Toast.makeText(PartyActivity.this, "Party Added Successfully!", Toast.LENGTH_SHORT).show();
                    // finish(); // Close the activity
                }
            }
        });
        partyList = new ArrayList<>();
        adapter = new PartyAdapter(this, partyList, position -> onEdit(position), position -> onDelete(position));
        recyclerView.setAdapter(adapter);
        loadingSkeleton = LoadingSkeleton.wrap(recyclerView);

        CompanyManager.getInstance().addTrackedListener(databaseReference, new ValueEventListener() {
            @SuppressLint("NotifyDataSetChanged")
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                partyList.clear();
                List<Party> tempPartyList = new ArrayList<>();
                for (DataSnapshot dataSnapshot : snapshot.getChildren()) {
                    //  Log.e("dataSnapshot", dataSnapshot.toString());
                    Party trip = dataSnapshot.getValue(Party.class);
                    if (trip != null) {
                        if (trip.getKey() == null || trip.getKey().trim().isEmpty()) {
                            trip.setKey(dataSnapshot.getKey());
                        }
                        tempPartyList.add(trip);
                    }
                }
                //Log.e("partyList", partyList.toString());
                Collections.sort(tempPartyList, new Comparator<Party>() {
                    @Override
                    public int compare(Party p1, Party p2) {
                        return Integer.compare(firstPageNumber(p1), firstPageNumber(p2));
                    }
                });
                partyList.addAll(tempPartyList);
                adapter.notifyDataSetChanged();
                loadingSkeleton.hide();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                loadingSkeleton.hide();
            }
        });
    }

    @Override protected void onDestroy() {
        CompanyManager.getInstance().removeTrackedListeners(databaseReference);
        super.onDestroy();
    }

    @SuppressLint("SetTextI18n")
    private void onEdit(int position) {
        Party obj = partyList.get(position);

        tv_Key.setText(obj.getKey());
        etPartyName.setText(obj.getPartyName());
        etPageNumber.setText(obj.getDisplayPageNumbersText());
        etRemark.setText(obj.getRemark());

        btnSubmit.setText("UPDATE PARTY");
        formCard.setVisibility(View.VISIBLE);
        addFab.setVisibility(View.GONE);
    }

    private void onDelete(int position) {
        if (position < 0 || position >= partyList.size()) return;
        Party party = partyList.get(position);
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Delete Party")
                .setMessage("Are you sure you want to delete party " + party.getPartyName() + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    String key = party.getKey();
                    if (key == null || key.trim().isEmpty()) {
                        Toast.makeText(this, "Cannot delete: party key is missing", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    databaseReference.child(key).removeValue().addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(this, "Party deleted successfully!", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "Failed to delete party", Toast.LENGTH_SHORT).show();
                        }
                    });
                }).show();
    }

    private int firstPageNumber(Party party) {
        List<String> pageNumbers = party.getDisplayPageNumbers();
        if (pageNumbers.isEmpty()) return Integer.MAX_VALUE;
        try {
            return Integer.parseInt(pageNumbers.get(0));
        } catch (NumberFormatException e) {
            AppLogger.logError("PartyActivity.firstPageNumber", e);
            return Integer.MAX_VALUE;
        }
    }

    private void clearForm() {
        tv_Key.setText("");
        etPartyName.setText("");
        etPageNumber.setText("");
        etRemark.setText("");
        btnSubmit.setText("Add Party");
        etPartyName.requestFocus();
        formCard.setVisibility(View.GONE);
        addFab.setVisibility(View.VISIBLE);
    }

}
