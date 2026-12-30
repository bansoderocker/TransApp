 package com.project.transapp;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.project.transapp.Adapter.TruckAdapter;
import com.project.transapp.Model.Truck;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class TruckActivity extends AppCompatActivity {
    private TextInputEditText etTruckNumber, etRemark;
    MaterialCheckBox cb_self_owned;
    private TextView tv_truckKey;
    private MaterialButton btnSubmit;
    private MaterialCardView formCard;
    private FloatingActionButton addFab;
    private DatabaseReference databaseReference;
    private TruckAdapter adapter;
    private LoadingSkeleton.Controller loadingSkeleton;

    private List<Truck> truckList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_truck);
        SystemBarInsets.apply(this);
        CompanyManager.getInstance().showCompanyBanner(this);
        // Initialize Views
        etTruckNumber = findViewById(R.id.et_truck_number);
        etRemark = findViewById(R.id.et_remark);
        tv_truckKey = findViewById(R.id.tv_truck_key);
        btnSubmit = findViewById(R.id.btn_submit_truck);
        cb_self_owned = findViewById(R.id.cb_self_owned);
        formCard = findViewById(R.id.truck_form_card);
        addFab = findViewById(R.id.fab_add_truck);
        formCard.setVisibility(View.GONE);
        addFab.setOnClickListener(v -> { clearForm(); formCard.setVisibility(View.VISIBLE); addFab.setVisibility(View.GONE); });
        databaseReference = CompanyManager.getInstance().getCompanyReference("truck");
        RecyclerView recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // Button Click Listener
        btnSubmit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String TruckNumber = Objects.requireNonNull(etTruckNumber.getText()).toString().trim();
                String remark = Objects.requireNonNull(etRemark.getText()).toString().trim();
                String existingKey = Objects.requireNonNull(tv_truckKey.getText()).toString().trim();
                Toast.makeText(getApplicationContext(), "existingKey " + existingKey, Toast.LENGTH_SHORT).show();

                Boolean isSelfOwned = cb_self_owned.isChecked();

                if (TruckNumber.isEmpty()) {
                    Toast.makeText(getApplicationContext(), "Please fill all fields", Toast.LENGTH_SHORT).show();
                } else {

                    // TODO: Save data to database or perform required action
                    String createdOn = new SimpleDateFormat("MM/dd/yyyy HH:mm:ss", Locale.getDefault()).format(new Date());
                    String key = "truck-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
                    if (!existingKey.isEmpty()) key = existingKey;
                    Toast.makeText(getApplicationContext(), "key " + key, Toast.LENGTH_SHORT).show();

                    // Create Truck Object
                    Map<String, Object> truck = new HashMap<>();
                    truck.put("key", key);
                    truck.put("TruckNumber", TruckNumber);
                    truck.put("truckNumber", TruckNumber);
                    truck.put("name", TruckNumber);
                    truck.put("remark", remark);
                    truck.put("selfOwned", isSelfOwned);
                    CompanyManager.attachAuditFields(truck, existingKey.isEmpty());
                    databaseReference.child(key).updateChildren(truck).addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(getApplicationContext(), "Truck Added Successfully!", Toast.LENGTH_SHORT).show();
                            etTruckNumber.setText("");
                            etRemark.setText("");
                            tv_truckKey.setText("");
                            cb_self_owned.setChecked(false);
                            btnSubmit.setText("ADD TRUCK");
                            formCard.setVisibility(View.GONE); addFab.setVisibility(View.VISIBLE);
                        } else {
                            Toast.makeText(getApplicationContext(), "Failed to add party", Toast.LENGTH_SHORT).show();
                        }
                    });

                    // Toast.makeText(getApplicationContext(), "Truck Added Successfully!", Toast.LENGTH_SHORT).show();
                    //  finish(); // Close the activity
                }
            }
        });
        truckList = new ArrayList<>();
        adapter = new TruckAdapter(this, truckList, position -> onEdit(position), position -> onDelete(position));
        recyclerView.setAdapter(adapter);
        loadingSkeleton = LoadingSkeleton.wrap(recyclerView);

        CompanyManager.getInstance().addTrackedListener(databaseReference, new ValueEventListener() {
            @SuppressLint("NotifyDataSetChanged")
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                truckList.clear();
                for (DataSnapshot dataSnapshot : snapshot.getChildren()) {
                    Log.e("dataSnapshot", dataSnapshot.toString());
                    Truck trip = dataSnapshot.getValue(Truck.class);
                    if (trip != null) {
                        if (trip.getKey() == null || trip.getKey().trim().isEmpty()) {
                            trip.setKey(dataSnapshot.getKey());
                        }
                        truckList.add(trip);
                    }
                }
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
        Truck truck = truckList.get(position);
        etTruckNumber.setText(truck.getTruckNumber());
        etRemark.setText(truck.getRemark());
        tv_truckKey.setText(truck.getKey());
        cb_self_owned.setChecked(truck.isSelfOwned());
        btnSubmit.setText("UPDATE TRUCK");
        formCard.setVisibility(View.VISIBLE); addFab.setVisibility(View.GONE);
    }

    private void clearForm() { etTruckNumber.setText(""); etRemark.setText(""); tv_truckKey.setText(""); cb_self_owned.setChecked(false); btnSubmit.setText("ADD TRUCK"); }

    private void onDelete(int position) {
        if (position < 0 || position >= truckList.size()) return;
        Truck truck = truckList.get(position);
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Delete Truck")
                .setMessage("Are you sure you want to delete truck " + truck.getTruckNumber() + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    String key = truck.getKey();
                    if (key == null || key.trim().isEmpty()) {
                        Toast.makeText(this, "Cannot delete: truck key is missing", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    databaseReference.child(key).removeValue().addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(this, "Truck deleted successfully!", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "Failed to delete truck", Toast.LENGTH_SHORT).show();
                        }
                    });
                }).show();
    }
}
