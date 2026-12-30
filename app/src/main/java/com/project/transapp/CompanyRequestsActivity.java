package com.project.transapp;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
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

public class CompanyRequestsActivity extends AppCompatActivity {
    private String companyId;
    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private TextView emptyView;
    private RequestAdapter adapter;
    private DatabaseReference requestsRef;
    private ValueEventListener requestsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CompanyManager manager = CompanyManager.getInstance();
        manager.init(this);
        if (!manager.hasActiveCompany()) {
            finish();
            return;
        }
        companyId = manager.getActiveCompanyId();
        setContentView(R.layout.activity_company_requests);
        SystemBarInsets.apply(this);

        Toolbar toolbar = findViewById(R.id.toolbar_requests);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        ((TextView) findViewById(R.id.tv_requests_company)).setText(manager.getActiveCompanyName());
        recyclerView = findViewById(R.id.recycler_company_requests);
        progressBar = findViewById(R.id.progress_requests);
        emptyView = findViewById(R.id.tv_requests_empty);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RequestAdapter(new ArrayList<>(), this::approveRequest, this::rejectRequest);
        recyclerView.setAdapter(adapter);
        requestsRef = FirebaseDatabase.getInstance().getReference("companyRequests").child(companyId);
        verifyOwnerAndLoad();
    }

    private void verifyOwnerAndLoad() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        if (CompanyManager.getInstance().isCurrentOwner()) {
            loadRequests();
            return;
        }
        FirebaseDatabase.getInstance().getReference("owners").child(companyId).get()
                .addOnSuccessListener(snapshot -> {
                    if (user.getUid().equals(snapshot.getValue(String.class))) loadRequests();
                    else verifyProfileOwner(user);
                })
                .addOnFailureListener(error -> verifyProfileOwner(user));
    }

    private void verifyProfileOwner(FirebaseUser user) {
        FirebaseDatabase.getInstance().getReference("companies").child(companyId)
                .child("profile").child("ownerUid").get()
                .addOnSuccessListener(snapshot -> {
                    if (user.getUid().equals(snapshot.getValue(String.class))) loadRequests();
                    else denyOwnerAccess();
                })
                .addOnFailureListener(error -> denyOwnerAccess());
    }

    private void denyOwnerAccess() {
        Toast.makeText(this, "Only the company owner can manage requests", Toast.LENGTH_LONG).show();
        finish();
    }

    private void loadRequests() {
        progressBar.setVisibility(View.VISIBLE);
        requestsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                progressBar.setVisibility(View.GONE);
                List<CompanyMember> requests = new ArrayList<>();
                for (DataSnapshot item : snapshot.getChildren()) {
                    if (!"pending".equalsIgnoreCase(item.child("status").getValue(String.class))) continue;
                    String uid = item.getKey();
                    if (uid == null) continue;
                    String name = item.child("name").getValue(String.class);
                    String email = item.child("email").getValue(String.class);
                    String phone = item.child("phone").getValue(String.class);
                    requests.add(new CompanyMember(uid, name == null || name.isEmpty() ? "New member" : name,
                            email == null ? "" : email, phone == null ? "" : phone, "Pending"));
                }
                adapter.setItems(requests);
                emptyView.setVisibility(requests.isEmpty() ? View.VISIBLE : View.GONE);
                recyclerView.setVisibility(requests.isEmpty() ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(CompanyRequestsActivity.this, error.getMessage(), Toast.LENGTH_LONG).show();
            }
        };
        requestsRef.addValueEventListener(requestsListener);
    }

    private void approveRequest(CompanyMember request) {
        Map<String, Object> member = new HashMap<>();
        member.put("name", request.getName());
        member.put("email", request.getEmail() == null ? "" : request.getEmail());
        member.put("phone", request.getPhone() == null ? "" : request.getPhone());
        member.put("role", "Member");
        Map<String, Object> updates = new HashMap<>();
        updates.put("members/" + companyId + "/" + request.getUid(), member);
        updates.put("userCompanies/" + request.getUid() + "/" + companyId, true);
        updates.put("companyRequests/" + companyId + "/" + request.getUid(), null);
        FirebaseDatabase.getInstance().getReference().updateChildren(updates).addOnCompleteListener(task ->
                Toast.makeText(this, task.isSuccessful() ? "Request approved" : "Could not approve request",
                        Toast.LENGTH_SHORT).show());
    }

    private void rejectRequest(CompanyMember request) {
        requestsRef.child(request.getUid()).removeValue().addOnCompleteListener(task ->
                Toast.makeText(this, task.isSuccessful() ? "Request rejected" : "Could not reject request",
                        Toast.LENGTH_SHORT).show());
    }

    @Override
    protected void onDestroy() {
        if (requestsRef != null && requestsListener != null) requestsRef.removeEventListener(requestsListener);
        super.onDestroy();
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private static class RequestAdapter extends RecyclerView.Adapter<RequestAdapter.RequestHolder> {
        interface Action { void run(CompanyMember request); }
        private final List<CompanyMember> items;
        private final Action approve;
        private final Action reject;

        RequestAdapter(List<CompanyMember> items, Action approve, Action reject) {
            this.items = items;
            this.approve = approve;
            this.reject = reject;
        }

        void setItems(List<CompanyMember> newItems) {
            items.clear();
            items.addAll(newItems);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public RequestHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_company_request, parent, false);
            return new RequestHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull RequestHolder holder, int position) {
            CompanyMember request = items.get(position);
            holder.name.setText(request.getName());
            holder.email.setText(request.getEmail() == null || request.getEmail().isEmpty() ? "No email provided" : request.getEmail());
            holder.approve.setOnClickListener(v -> approve.run(request));
            holder.reject.setOnClickListener(v -> reject.run(request));
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class RequestHolder extends RecyclerView.ViewHolder {
            final TextView name, email;
            final MaterialButton approve, reject;
            RequestHolder(@NonNull View itemView) {
                super(itemView);
                name = itemView.findViewById(R.id.tv_request_name);
                email = itemView.findViewById(R.id.tv_request_email);
                approve = itemView.findViewById(R.id.btn_approve_request);
                reject = itemView.findViewById(R.id.btn_reject_request);
            }
        }
    }
}
