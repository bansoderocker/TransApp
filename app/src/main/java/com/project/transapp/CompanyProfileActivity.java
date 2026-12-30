package com.project.transapp;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.HashMap;
import java.util.Map;

public class CompanyProfileActivity extends AppCompatActivity {
    private String companyId;
    private TextInputEditText companyName, ownerName, contactNumber, email, address, gstin;
    private MaterialButton saveButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CompanyManager.getInstance().init(this);
        if (!CompanyManager.getInstance().hasActiveCompany()) {
            finish();
            return;
        }
        companyId = CompanyManager.getInstance().getActiveCompanyId();
        buildScreen();
        verifyOwnerAndLoad();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.background_color));

        Toolbar toolbar = new Toolbar(this);
        toolbar.setTitle("Edit Company Profile");
        toolbar.setTitleTextColor(getColor(R.color.text_primary));
        toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, getResources().getDimensionPixelSize(com.google.android.material.R.dimen.abc_action_bar_default_height_material)));

        ScrollView scroll = new ScrollView(this);
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(20);
        fields.setPadding(padding, padding, padding, padding);
        companyName = addField(fields, "Company Name", false);
        ownerName = addField(fields, "Owner / Contact Person", false);
        contactNumber = addField(fields, "Contact Number", false);
        email = addField(fields, "Email", false);
        address = addField(fields, "Address", true);
        gstin = addField(fields, "GSTIN", false);
        saveButton = new MaterialButton(this);
        saveButton.setText("Save Changes");
        saveButton.setAllCaps(false);
        saveButton.setOnClickListener(v -> saveProfile());
        fields.addView(saveButton, new LinearLayout.LayoutParams(-1, dp(52)));
        scroll.addView(fields);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        SystemBarInsets.apply(this, root);
    }

    private TextInputEditText addField(LinearLayout parent, String hint, boolean multiline) {
        TextInputLayout wrapper = new TextInputLayout(this);
        wrapper.setHint(hint);
        wrapper.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        LinearLayout.LayoutParams wrapperParams = new LinearLayout.LayoutParams(-1, -2);
        wrapperParams.bottomMargin = dp(12);
        TextInputEditText input = new TextInputEditText(wrapper.getContext());
        if (multiline) {
            input.setMinLines(2);
            input.setGravity(android.view.Gravity.TOP);
        }
        wrapper.addView(input, new LinearLayout.LayoutParams(-1, -2));
        parent.addView(wrapper, wrapperParams);
        return input;
    }

    private void verifyOwnerAndLoad() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        DatabaseReference ownerRef = FirebaseDatabase.getInstance().getReference("owners").child(companyId);
        ownerRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String ownerUid = snapshot.getValue(String.class);
                if (user.getUid().equals(ownerUid) || CompanyManager.getInstance().isCurrentOwner()) {
                    loadProfile();
                } else {
                    Toast.makeText(CompanyProfileActivity.this, "Only the company owner can edit this profile", Toast.LENGTH_LONG).show();
                    finish();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (CompanyManager.getInstance().isCurrentOwner()) loadProfile();
                else {
                    Toast.makeText(CompanyProfileActivity.this, error.getMessage(), Toast.LENGTH_LONG).show();
                    finish();
                }
            }
        });
    }

    private void loadProfile() {
        FirebaseDatabase.getInstance().getReference("companies").child(companyId).child("profile").get()
                .addOnSuccessListener(snapshot -> {
                    String loadedCompanyName = snapshot.child("companyName").getValue(String.class);
                    companyName.setText(loadedCompanyName);
                    Map<String, Object> directoryEntry = new HashMap<>();
                    directoryEntry.put("companyName", loadedCompanyName == null ? "" : loadedCompanyName);
                    directoryEntry.put("ownerName", snapshot.child("ownerName").getValue(String.class));
                    directoryEntry.put("address", snapshot.child("address").getValue(String.class));
                    directoryEntry.put("email", snapshot.child("email").getValue(String.class));
                    FirebaseDatabase.getInstance().getReference("companyDirectory").child(companyId).setValue(directoryEntry);
                    ownerName.setText(snapshot.child("ownerName").getValue(String.class));
                    contactNumber.setText(snapshot.child("contactNumber").getValue(String.class));
                    email.setText(snapshot.child("email").getValue(String.class));
                    address.setText(snapshot.child("address").getValue(String.class));
                    gstin.setText(snapshot.child("gstin").getValue(String.class));
                })
                .addOnFailureListener(error -> Toast.makeText(this, "Could not load company profile: " + error.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void saveProfile() {
        String name = value(companyName);
        String person = value(ownerName);
        String phone = value(contactNumber);
        String mail = value(email);
        String postalAddress = value(address);
        String taxId = value(gstin);
        if (name.isEmpty()) {
            companyName.setError("Company name is required");
            return;
        }

        saveButton.setEnabled(false);
        Map<String, Object> updates = new HashMap<>();
        updates.put("companyName", name);
        updates.put("ownerName", person);
        updates.put("contactNumber", phone);
        updates.put("email", mail);
        updates.put("address", postalAddress);
        updates.put("gstin", taxId);

        Map<String, Object> rootUpdates = new HashMap<>();
        for (Map.Entry<String, Object> entry : updates.entrySet()) {
            rootUpdates.put("companies/" + companyId + "/profile/" + entry.getKey(), entry.getValue());
        }
        rootUpdates.put("companyDirectory/" + companyId + "/companyName", name);
        rootUpdates.put("companyDirectory/" + companyId + "/ownerName", person);
        rootUpdates.put("companyDirectory/" + companyId + "/address", postalAddress);
        rootUpdates.put("companyDirectory/" + companyId + "/email", mail);
        FirebaseDatabase.getInstance().getReference().updateChildren(rootUpdates).addOnCompleteListener(task -> {
                    saveButton.setEnabled(true);
                    if (!task.isSuccessful()) {
                        Toast.makeText(this, "Could not save company profile", Toast.LENGTH_LONG).show();
                        return;
                    }
                    String uid = FirebaseAuth.getInstance().getCurrentUser() == null ? null : FirebaseAuth.getInstance().getCurrentUser().getUid();
                    if (uid != null) {
                        Map<String, Object> memberUpdates = new HashMap<>();
                        memberUpdates.put("name", person);
                        memberUpdates.put("email", mail);
                        memberUpdates.put("phone", phone);
                        FirebaseDatabase.getInstance().getReference("members").child(companyId).child(uid).updateChildren(memberUpdates);
                    }
                    CompanyManager.getInstance().setActiveCompany(this, companyId, name, "Owner", uid);
                    Toast.makeText(this, "Company profile updated", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private String value(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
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
