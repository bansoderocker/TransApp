package com.project.transapp;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.project.transapp.Model.CompanyMember;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class MembersActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private TextView tvCompanyHeader;
    private MaterialButton btnAddMember;
    private MaterialButton btnMemberRequests;
    private MemberAdapter adapter;

    private DatabaseReference membersRef;
    private ValueEventListener membersListener;
    private String companyId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_members);
        SystemBarInsets.apply(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Company Members");
        }

        CompanyManager.getInstance().init(this);
        if (!CompanyManager.getInstance().hasActiveCompany()) {
            Toast.makeText(this, "No active company selected", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        companyId = CompanyManager.getInstance().getActiveCompanyId();
        membersRef = FirebaseDatabase.getInstance().getReference("members/" + companyId);

        tvCompanyHeader = findViewById(R.id.tv_company_header);
        tvCompanyHeader.setText(CompanyManager.getInstance().getActiveCompanyName());

        recyclerView = findViewById(R.id.recycler_members);
        progressBar = findViewById(R.id.progress_bar);
        btnAddMember = findViewById(R.id.btn_add_member);
        btnAddMember.setVisibility(View.GONE);
        btnMemberRequests = findViewById(R.id.btn_member_requests);
        btnMemberRequests.setVisibility(View.GONE);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MemberAdapter(new ArrayList<>(), false, this::editMember, this::confirmRemoveMember, this::shareInvitation);
        recyclerView.setAdapter(adapter);

        btnAddMember.setOnClickListener(v -> showAddMemberDialog());
        btnMemberRequests.setOnClickListener(v -> startActivity(new Intent(this, CompanyRequestsActivity.class)));

        verifyOwnerAccess();
        loadMembers();
    }

    private void verifyOwnerAccess() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        boolean cachedOwner = CompanyManager.getInstance().isCurrentOwner();
        setOwnerControls(cachedOwner);
        FirebaseDatabase.getInstance().getReference("owners").child(companyId).get()
                .addOnSuccessListener(snapshot -> {
                    String ownerUid = snapshot.getValue(String.class);
                    if (user.getUid().equals(ownerUid)) {
                        setOwnerControls(true);
                    } else {
                        verifyProfileOwner(user, cachedOwner);
                    }
                })
                .addOnFailureListener(error -> verifyProfileOwner(user, cachedOwner));
    }

    private void verifyProfileOwner(FirebaseUser user, boolean cachedOwner) {
        FirebaseDatabase.getInstance().getReference("companies").child(companyId)
                .child("profile").child("ownerUid").get()
                .addOnSuccessListener(snapshot -> {
                    String ownerUid = snapshot.getValue(String.class);
                    setOwnerControls(cachedOwner || user.getUid().equals(ownerUid));
                })
                .addOnFailureListener(error -> setOwnerControls(cachedOwner));
    }

    private void setOwnerControls(boolean isOwner) {
        adapter.setOwner(isOwner);
        btnAddMember.setVisibility(isOwner ? View.VISIBLE : View.GONE);
        btnMemberRequests.setVisibility(isOwner ? View.VISIBLE : View.GONE);
    }

    private void loadMembers() {
        progressBar.setVisibility(View.VISIBLE);
        membersListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                progressBar.setVisibility(View.GONE);
                List<CompanyMember> list = new ArrayList<>();
                for (DataSnapshot item : snapshot.getChildren()) {
                    String uid = item.getKey();
                    if (uid == null) continue;
                    String name = item.child("name").getValue(String.class);
                    String email = item.child("email").getValue(String.class);
                    String phone = item.child("phone").getValue(String.class);
                    String role = item.child("role").getValue(String.class);
                    list.add(new CompanyMember(uid, name != null ? name : "Member", email, phone, role));
                }
                adapter.setItems(list);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(MembersActivity.this, error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };
        membersRef.addValueEventListener(membersListener);
    }

    @Override
    protected void onDestroy() {
        if (membersRef != null && membersListener != null) {
            membersRef.removeEventListener(membersListener);
        }
        super.onDestroy();
    }

    private void showAddMemberDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.grid_item, null); // custom layout or programmatic
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Member to Company");

        View form = getLayoutInflater().inflate(R.layout.activity_driver, null); // custom dialog layout
        // Programmatic dialog construction
        LinearLayoutManager layout = new LinearLayoutManager(this);

        final EditText etName = new EditText(this);
        etName.setHint("Member Full Name");
        final EditText etEmail = new EditText(this);
        etEmail.setHint("Email Address");
        final EditText etPhone = new EditText(this);
        etPhone.setHint("Phone Number");

        final AutoCompleteTextView etRole = new AutoCompleteTextView(this);
        etRole.setHint("Role (Manager / Member)");
        String[] roles = new String[]{"Manager", "Member", "Accountant"};
        etRole.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, roles));

        android.widget.LinearLayout container = new android.widget.LinearLayout(this);
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        container.setPadding(40, 20, 40, 20);
        container.addView(etName);
        container.addView(etEmail);
        container.addView(etPhone);
        container.addView(etRole);

        builder.setView(container);
        builder.setPositiveButton("Add Member", (dialog, which) -> {
            String name = etName.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String phone = etPhone.getText().toString().trim();
            String role = etRole.getText().toString().trim();
            if (role.isEmpty()) role = "Member";

            if (TextUtils.isEmpty(email) || TextUtils.isEmpty(name)) {
                Toast.makeText(this, "Name and Email are required", Toast.LENGTH_SHORT).show();
                return;
            }

            createOrAddMemberAccount(name, email, phone, role);
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void createOrAddMemberAccount(String name, String email, String phone, String role) {
        progressBar.setVisibility(View.VISIBLE);
        try {
            FirebaseApp primaryApp = FirebaseApp.getInstance();
            FirebaseOptions options = primaryApp.getOptions();

            FirebaseApp secondaryApp;
            try {
                secondaryApp = FirebaseApp.getInstance("SecondaryAuthApp");
            } catch (Exception e) {
                secondaryApp = FirebaseApp.initializeApp(this, options, "SecondaryAuthApp");
            }

            FirebaseAuth secondaryAuth = FirebaseAuth.getInstance(secondaryApp);
            String tempPassword = "Pass@" + UUID.randomUUID().toString().substring(0, 8);

            secondaryAuth.createUserWithEmailAndPassword(email, tempPassword)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful() && secondaryAuth.getCurrentUser() != null) {
                            String newUid = secondaryAuth.getCurrentUser().getUid();
                            secondaryAuth.signOut();

                            saveMemberToCompany(newUid, name, email, phone, role);
                            shareInvitation(new CompanyMember(newUid, name, email, phone, role));
                        } else {
                            progressBar.setVisibility(View.GONE);
                            Exception exc = task.getException();
                            if (exc instanceof FirebaseAuthUserCollisionException) {
                                promptForMyIdAndAdd(email, name, phone, role);
                            } else {
                                String msg = exc != null ? exc.getLocalizedMessage() : "Could not create user account";
                                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                            }
                        }
                    });

        } catch (Exception e) {
            progressBar.setVisibility(View.GONE);
            AppLogger.logError("MembersActivity.createOrAddMemberAccount", e);
            promptForMyIdAndAdd(email, name, phone, role);
        }
    }

    private void promptForMyIdAndAdd(String email, String name, String phone, String role) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Existing Account Detected");
        builder.setMessage("This email already has an account. Ask the person for their 'My ID' (User UID) to add them to your company.");

        final EditText etMyId = new EditText(this);
        etMyId.setHint("Enter Person's My ID (UID)");

        android.widget.LinearLayout container = new android.widget.LinearLayout(this);
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        container.setPadding(40, 20, 40, 20);
        container.addView(etMyId);
        builder.setView(container);

        builder.setPositiveButton("Add by My ID", (dialog, which) -> {
            String uid = etMyId.getText().toString().trim();
            if (TextUtils.isEmpty(uid)) {
                Toast.makeText(this, "My ID is required", Toast.LENGTH_SHORT).show();
                return;
            }
            saveMemberToCompany(uid, name, email, phone, role);
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void saveMemberToCompany(String uid, String name, String email, String phone, String role) {
        DatabaseReference db = FirebaseDatabase.getInstance().getReference();
        Map<String, Object> memberData = new HashMap<>();
        memberData.put("name", name);
        memberData.put("email", email);
        memberData.put("phone", phone);
        memberData.put("role", role);

        db.child("members").child(companyId).child(uid).setValue(memberData).addOnCompleteListener(t1 -> {
            if (!t1.isSuccessful()) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(this, "Error adding company member", Toast.LENGTH_SHORT).show();
                return;
            }
            db.child("userCompanies").child(uid).child(companyId).setValue(true).addOnCompleteListener(t2 -> {
                progressBar.setVisibility(View.GONE);
                if (t2.isSuccessful()) {
                    FirebaseAuth.getInstance().sendPasswordResetEmail(email);
                    Toast.makeText(this, "Member added. Password setup email sent.", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Error adding member mapping", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void editMember(CompanyMember member) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit Member Role");

        final EditText etName = new EditText(this);
        etName.setText(member.getName());
        final EditText etPhone = new EditText(this);
        etPhone.setText(member.getPhone());

        final AutoCompleteTextView etRole = new AutoCompleteTextView(this);
        etRole.setText(member.getRole());
        String[] roles = new String[]{"Manager", "Member", "Accountant", "Owner"};
        etRole.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, roles));

        android.widget.LinearLayout container = new android.widget.LinearLayout(this);
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        container.setPadding(40, 20, 40, 20);
        container.addView(etName);
        container.addView(etPhone);
        container.addView(etRole);
        builder.setView(container);

        builder.setPositiveButton("Save", (dialog, which) -> {
            Map<String, Object> update = new HashMap<>();
            update.put("name", etName.getText().toString().trim());
            update.put("phone", etPhone.getText().toString().trim());
            update.put("role", etRole.getText().toString().trim());

            membersRef.child(member.getUid()).updateChildren(update);
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void confirmRemoveMember(CompanyMember member) {
        String currentOwnerUid = CompanyManager.getInstance().getActiveOwnerUid();
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (member.getUid().equals(currentOwnerUid) || (currentUser != null && member.getUid().equals(currentUser.getUid()))) {
            Toast.makeText(this, "The company owner cannot be removed from their own company", Toast.LENGTH_LONG).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Remove Member")
                .setMessage("Remove " + member.getName() + " from " + CompanyManager.getInstance().getActiveCompanyName() + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (d, w) -> {
                    DatabaseReference db = FirebaseDatabase.getInstance().getReference();
                    db.child("members").child(companyId).child(member.getUid()).removeValue().addOnCompleteListener(memberTask -> {
                        if (!memberTask.isSuccessful()) {
                            Toast.makeText(this, "Could not remove member", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        db.child("userCompanies").child(member.getUid()).child(companyId).removeValue().addOnCompleteListener(mappingTask ->
                                Toast.makeText(this, mappingTask.isSuccessful() ? "Member removed" : "Member removed, but company mapping could not be cleared", Toast.LENGTH_SHORT).show());
                    });
                })
                .show();
    }

    private void shareInvitation(CompanyMember member) {
        String message = "You have been added to " + CompanyManager.getInstance().getActiveCompanyName() + " on vTrans App!\n\n" +
                "Login Email: " + member.getEmail() + "\n" +
                "Role: " + member.getRole() + "\n\n" +
                "Please check your email to set/reset your password, then sign in to vTrans App.\n" +
                "App Download Link: https://play.google.com/store/apps/details?id=" + getPackageName();

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, message);
        startActivity(Intent.createChooser(intent, "Share Member Invitation"));
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private static class MemberAdapter extends RecyclerView.Adapter<MemberAdapter.ViewHolder> {
        private final List<CompanyMember> items;
        private boolean isOwner;
        private final OnMemberActionListener editListener;
        private final OnMemberActionListener deleteListener;
        private final OnMemberActionListener shareListener;

        interface OnMemberActionListener {
            void onAction(CompanyMember member);
        }

        MemberAdapter(List<CompanyMember> items, boolean isOwner, OnMemberActionListener editListener,
                      OnMemberActionListener deleteListener, OnMemberActionListener shareListener) {
            this.items = items;
            this.isOwner = isOwner;
            this.editListener = editListener;
            this.deleteListener = deleteListener;
            this.shareListener = shareListener;
        }

        void setItems(List<CompanyMember> newItems) {
            items.clear();
            items.addAll(newItems);
            notifyDataSetChanged();
        }

        void setOwner(boolean isOwner) {
            this.isOwner = isOwner;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_member, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            CompanyMember item = items.get(position);
            holder.tvName.setText(item.getName());
            holder.tvEmail.setText(item.getEmail() != null ? item.getEmail() : "");
            holder.tvPhone.setText(item.getPhone() != null ? item.getPhone() : "");
            holder.tvRole.setText(item.getRole());

            if (!isOwner) {
                holder.btnShare.setVisibility(View.GONE);
                holder.btnEdit.setVisibility(View.GONE);
                holder.btnDelete.setVisibility(View.GONE);
            } else {
                holder.btnShare.setVisibility(View.VISIBLE);
                holder.btnEdit.setVisibility(View.VISIBLE);
                holder.btnDelete.setVisibility(View.VISIBLE);
            }

            String ownerUid = CompanyManager.getInstance().getActiveOwnerUid();
            if (!isOwner || item.getUid().equals(ownerUid)) {
                holder.btnDelete.setVisibility(View.GONE);
            }

            holder.btnShare.setOnClickListener(v -> shareListener.onAction(item));
            holder.btnEdit.setOnClickListener(v -> editListener.onAction(item));
            holder.btnDelete.setOnClickListener(v -> deleteListener.onAction(item));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final TextView tvName, tvEmail, tvPhone, tvRole;
            final ImageView btnShare, btnEdit, btnDelete;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_member_name);
                tvEmail = itemView.findViewById(R.id.tv_member_email);
                tvPhone = itemView.findViewById(R.id.tv_member_phone);
                tvRole = itemView.findViewById(R.id.tv_member_role);
                btnShare = itemView.findViewById(R.id.btn_share_member);
                btnEdit = itemView.findViewById(R.id.btn_edit_member);
                btnDelete = itemView.findViewById(R.id.btn_delete_member);
            }
        }
    }
}
