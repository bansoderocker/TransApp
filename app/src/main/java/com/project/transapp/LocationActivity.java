package com.project.transapp;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LocationActivity extends AppCompatActivity {
    private final List<LocationItem> items = new ArrayList<>();
    private DatabaseReference locations;
    private ValueEventListener listener;
    private LocationAdapter adapter;
    private MaterialCardView form;
    private FloatingActionButton add;
    private TextInputEditText name;
    private String editKey;
    private LoadingSkeleton.Controller loadingSkeleton;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_location); SystemBarInsets.apply(this);
        CompanyManager.getInstance().showCompanyBanner(this);
        locations = CompanyManager.getInstance().getCompanyReference("location");
        form = findViewById(R.id.location_form_card); add = findViewById(R.id.location_add); name = findViewById(R.id.location_name);
        MaterialButton save = findViewById(R.id.location_save), cancel = findViewById(R.id.location_cancel);
        RecyclerView list = findViewById(R.id.location_list); list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new LocationAdapter(); list.setAdapter(adapter); loadingSkeleton = LoadingSkeleton.wrap(list); form.setVisibility(View.GONE);
        add.setOnClickListener(v -> openAdd()); cancel.setOnClickListener(v -> closeForm()); save.setOnClickListener(v -> save());
        listener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                items.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    Long deleted = child.child("isdelete").getValue(Long.class);
                    if (deleted != null && deleted == 1L) continue;
                    String value = child.child("name").getValue(String.class);
                    if (value == null) value = child.child("locationName").getValue(String.class);
                    if (value != null && child.getKey() != null) items.add(new LocationItem(child.getKey(), value));
                }
                adapter.notifyDataSetChanged();
                loadingSkeleton.hide();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) { loadingSkeleton.hide(); Toast.makeText(LocationActivity.this, "Could not load locations", Toast.LENGTH_SHORT).show(); }
        };
        CompanyManager.getInstance().addTrackedListener(locations, listener);
    }
    private void openAdd() { editKey = null; name.setText(""); findViewById(R.id.location_save).setContentDescription("Add location"); form.setVisibility(View.VISIBLE); add.setVisibility(View.GONE); }
    private void closeForm() { form.setVisibility(View.GONE); add.setVisibility(View.VISIBLE); }
    private void save() {
        String value = name.getText() == null ? "" : name.getText().toString().trim();
        if (value.isEmpty()) { name.setError("Enter a location name"); return; }
        DatabaseReference target = editKey == null ? locations.push() : locations.child(editKey);
        Map<String,Object> fields = new HashMap<>(); fields.put("name", value); fields.put("locationName", value);
        if (editKey == null) fields.put("key", target.getKey());
        CompanyManager.attachAuditFields(fields, editKey == null);
        target.updateChildren(fields).addOnCompleteListener(task -> {
            if (task.isSuccessful()) { closeForm(); Toast.makeText(this, "Location saved", Toast.LENGTH_SHORT).show(); }
            else Toast.makeText(this, "Could not save location", Toast.LENGTH_SHORT).show();
        });
    }
    private void edit(LocationItem item) { editKey = item.id; name.setText(item.name); form.setVisibility(View.VISIBLE); add.setVisibility(View.GONE); }
    private void softDelete(LocationItem item) {
        new AlertDialog.Builder(this).setTitle("Delete location").setMessage("Hide " + item.name + "?")
                .setNegativeButton("Cancel", null).setPositiveButton("Delete", (d,w) -> locations.child(item.id).updateChildren(CompanyManager.auditUpdate("isdelete", 1))) .show();
    }
    @Override protected void onDestroy() { CompanyManager.getInstance().removeTrackedListeners(locations); super.onDestroy(); }
    private static class LocationItem { final String id,name; LocationItem(String id,String name){this.id=id;this.name=name;} }

    /** Rows come from res/layout/item_location.xml; click listeners are set once per holder, not on every bind. */
    private class LocationAdapter extends RecyclerView.Adapter<LocationAdapter.Holder> {
        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_location, parent, false);
            return new Holder(view);
        }
        @Override public void onBindViewHolder(@NonNull Holder h, int pos) { h.title.setText(items.get(pos).name); }
        @Override public int getItemCount() { return items.size(); }

        class Holder extends RecyclerView.ViewHolder {
            final TextView title;
            Holder(@NonNull View v) {
                super(v);
                title = v.findViewById(R.id.tv_location_name);
                v.findViewById(R.id.btn_location_edit).setOnClickListener(x -> {
                    int p = getAdapterPosition();
                    if (p != RecyclerView.NO_POSITION) edit(items.get(p));
                });
                v.findViewById(R.id.btn_location_delete).setOnClickListener(x -> {
                    int p = getAdapterPosition();
                    if (p != RecyclerView.NO_POSITION) softDelete(items.get(p));
                });
            }
        }
    }
}
