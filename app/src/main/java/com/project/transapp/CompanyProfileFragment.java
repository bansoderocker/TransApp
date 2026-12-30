package com.project.transapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.DataSnapshot;

import java.util.HashMap;
import java.util.Map;

public class CompanyProfileFragment extends Fragment {
    public CompanyProfileFragment() {
        super(R.layout.fragment_company_profile);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        CompanyManager manager = CompanyManager.getInstance();
        String companyId = manager.getActiveCompanyId();
        if (companyId == null) return;

        TextView companyName = view.findViewById(R.id.profile_company_name);
        TextView ownerName = view.findViewById(R.id.profile_owner_name);
        TextView phone = view.findViewById(R.id.profile_phone);
        TextView email = view.findViewById(R.id.profile_email);
        TextView address = view.findViewById(R.id.profile_address);
        TextView gstin = view.findViewById(R.id.profile_gstin);
        MaterialButton editButton = view.findViewById(R.id.btn_edit_company_profile);
        MaterialButton deleteCompanyButton = view.findViewById(R.id.btn_delete_company);
        MaterialButton signOutButton = view.findViewById(R.id.btn_profile_sign_out);
        MaterialButton deleteAccountButton = view.findViewById(R.id.btn_delete_account);
        boolean cachedOwner = manager.isCurrentOwner();
        editButton.setVisibility(cachedOwner ? View.VISIBLE : View.GONE);
        deleteCompanyButton.setVisibility(cachedOwner ? View.VISIBLE : View.GONE);

        editButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CompanyProfileActivity.class)));
        deleteCompanyButton.setOnClickListener(v -> confirmSoftDeleteCompany(companyId));
        signOutButton.setOnClickListener(v -> {
            CompanyManager.getInstance().clearActiveCompany(requireContext());
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(requireContext(), LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            if (getActivity() != null) getActivity().finish();
        });
        deleteAccountButton.setOnClickListener(v -> confirmSoftDelete());
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        FirebaseDatabase.getInstance().getReference("owners").child(companyId).get()
                .addOnSuccessListener(ownerSnapshot -> {
                    if (isAdded() && user != null && user.getUid().equals(ownerSnapshot.getValue(String.class))) {
                        editButton.setVisibility(View.VISIBLE);
                        deleteCompanyButton.setVisibility(View.VISIBLE);
                    }
                });
        DatabaseReference profileRef = FirebaseDatabase.getInstance().getReference("companies")
                .child(companyId).child("profile");
        profileRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot profile) {
                if (!isAdded()) return;
                companyName.setText(display(profile.child("companyName").getValue(String.class)));
                ownerName.setText("Owner / Contact: " + display(profile.child("ownerName").getValue(String.class)));
                phone.setText("Phone: " + display(profile.child("contactNumber").getValue(String.class)));
                email.setText("Email: " + display(profile.child("email").getValue(String.class)));
                address.setText("Address: " + display(profile.child("address").getValue(String.class)));
                gstin.setText("GSTIN: " + display(profile.child("gstin").getValue(String.class)));

                String ownerUid = profile.child("ownerUid").getValue(String.class);
                boolean isOwner = (user != null && user.getUid().equals(ownerUid))
                        || (manager.getActiveOwnerUid() != null && user != null
                        && user.getUid().equals(manager.getActiveOwnerUid()))
                        || "Owner".equalsIgnoreCase(manager.getActiveCompanyRole());
                if (isOwner) {
                    editButton.setVisibility(View.VISIBLE);
                    deleteCompanyButton.setVisibility(View.VISIBLE);
                    Map<String, Object> directoryEntry = new HashMap<>();
                    directoryEntry.put("companyName", profile.child("companyName").getValue(String.class));
                    directoryEntry.put("ownerName", profile.child("ownerName").getValue(String.class));
                    directoryEntry.put("address", profile.child("address").getValue(String.class));
                    directoryEntry.put("email", profile.child("email").getValue(String.class));
                    FirebaseDatabase.getInstance().getReference("companyDirectory").child(companyId).setValue(directoryEntry);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (isAdded()) Toast.makeText(requireContext(), "Could not load company profile: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private String display(String value) {
        return value == null || value.trim().isEmpty() ? "—" : value;
    }

    private void confirmSoftDelete() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete Account")
                .setMessage("Your account will be marked deleted, you will be signed out, and sign-in will be blocked. Your company data will be retained. Continue?")
                .setNegativeButton("Keep Account", null)
                .setPositiveButton("Delete Account", (dialog, which) -> softDeleteAccount())
                .show();
    }

    private void softDeleteAccount() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        Map<String, Object> status = new HashMap<>();
        status.put("status", "deleted");
        status.put("deletedAt", ServerValue.TIMESTAMP);
        status.put("email", user.getEmail() == null ? "" : user.getEmail());
        FirebaseDatabase.getInstance().getReference("accountStatus").child(user.getUid()).setValue(status)
                .addOnCompleteListener(task -> {
                    if (!isAdded()) return;
                    if (!task.isSuccessful()) {
                        Toast.makeText(requireContext(), "Could not delete account: "
                                + (task.getException() == null ? "Permission denied" : task.getException().getMessage()),
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    CompanyManager.getInstance().clearActiveCompany(requireContext());
                    FirebaseAuth.getInstance().signOut();
                    Intent intent = new Intent(requireContext(), LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                    if (getActivity() != null) getActivity().finish();
                });
    }

    private void confirmSoftDeleteCompany(String companyId) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete Company")
                .setMessage("This will remove the company from every member’s company list and block access to its data. Company data will be retained. Continue?")
                .setNegativeButton("Keep Company", null)
                .setPositiveButton("Delete Company", (dialog, which) -> softDeleteCompany(companyId))
                .show();
    }

    private void softDeleteCompany(String companyId) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Toast.makeText(requireContext(), "Only the company owner can delete this company", Toast.LENGTH_LONG).show();
            return;
        }
        FirebaseDatabase.getInstance().getReference("owners").child(companyId).get()
                .addOnSuccessListener(owner -> {
                    if (user.getUid().equals(owner.getValue(String.class)) || CompanyManager.getInstance().isCurrentOwner()) {
                        performSoftDeleteCompany(companyId, user);
                    } else {
                        Toast.makeText(requireContext(), "Only the company owner can delete this company", Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(error -> {
                    if (CompanyManager.getInstance().isCurrentOwner()) performSoftDeleteCompany(companyId, user);
                    else Toast.makeText(requireContext(), "Could not verify company owner", Toast.LENGTH_LONG).show();
                });
    }

    private void performSoftDeleteCompany(String companyId, FirebaseUser user) {
        FirebaseDatabase.getInstance().getReference("members").child(companyId).get()
                .addOnSuccessListener(members -> {
                    Map<String, Object> updates = new HashMap<>();
                    Map<String, Object> status = new HashMap<>();
                    status.put("status", "deleted");
                    status.put("deletedAt", ServerValue.TIMESTAMP);
                    status.put("deletedBy", user.getUid());
                    updates.put("companyStatus/" + companyId, status);
                    updates.put("companyDirectory/" + companyId, null);
                    for (DataSnapshot member : members.getChildren()) {
                        String memberUid = member.getKey();
                        if (memberUid != null) updates.put("userCompanies/" + memberUid + "/" + companyId, null);
                    }
                    FirebaseDatabase.getInstance().getReference().updateChildren(updates).addOnCompleteListener(task -> {
                        if (!isAdded()) return;
                        if (!task.isSuccessful()) {
                            Toast.makeText(requireContext(), "Could not delete company: "
                                    + (task.getException() == null ? "Permission denied" : task.getException().getMessage()),
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        CompanyManager.getInstance().clearActiveCompany(requireContext());
                        Intent intent = new Intent(requireContext(), CompanySelectionActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                        if (getActivity() != null) getActivity().finish();
                    });
                })
                .addOnFailureListener(error -> Toast.makeText(requireContext(),
                        "Could not load company members: " + error.getMessage(), Toast.LENGTH_LONG).show());
    }
}
