package com.project.transapp;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.FirebaseDatabase;
import com.project.transapp.Model.Company;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CompanySelectionActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private TextView tvStatus, tvMyId;
    private TextView tvPendingRequests;
    private MaterialButton btnAddCompany, btnCopyMyId, btnSignOut;
    private MaterialButton btnRequestCompany;
    private CompanyAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_company_selection);
        SystemBarInsets.apply(this);

        CompanyManager.getInstance().init(this);

        recyclerView = findViewById(R.id.recycler_companies);
        progressBar = findViewById(R.id.progress_bar);
        tvStatus = findViewById(R.id.tv_status);
        tvPendingRequests = findViewById(R.id.tv_pending_company_requests);
        tvMyId = findViewById(R.id.tv_my_id);
        btnAddCompany = findViewById(R.id.btn_add_company);
        btnCopyMyId = findViewById(R.id.btn_copy_my_id);
        btnSignOut = findViewById(R.id.btn_sign_out);
        btnRequestCompany = findViewById(R.id.btn_request_company);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CompanyAdapter(new ArrayList<>(), this::onCompanySelected);
        recyclerView.setAdapter(adapter);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            tvMyId.setText(user.getUid());
        }

        btnCopyMyId.setOnClickListener(v -> {
            if (user != null) {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData clip = ClipData.newPlainText("My ID", user.getUid());
                if (clipboard != null) {
                    clipboard.setPrimaryClip(clip);
                    Toast.makeText(this, "Copied My ID: " + user.getUid(), Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnAddCompany.setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterCompanyActivity.class));
        });

        btnRequestCompany.setOnClickListener(v -> showCompanyRequestDialog());

        btnSignOut.setOnClickListener(v -> {
            CompanyManager.getInstance().clearActiveCompany(this);
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });

        loadUserCompanies();
    }

    private void showCompanyRequestDialog() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        FirebaseDatabase.getInstance().getReference("companyDirectory").get()
                .addOnSuccessListener(directory -> {
                    List<DataSnapshot> companies = new ArrayList<>();
                    List<String> names = new ArrayList<>();
                    for (DataSnapshot item : directory.getChildren()) {
                        String name = item.child("companyName").getValue(String.class);
                        if (name == null || name.trim().isEmpty()) continue;
                        companies.add(item);
                        names.add(name);
                    }
                    if (companies.isEmpty()) {
                        Toast.makeText(this, "No companies are available to request yet", Toast.LENGTH_LONG).show();
                        return;
                    }
                    names.add(0, "Please select company name");
                    Spinner companyDropdown = new Spinner(this, Spinner.MODE_DROPDOWN);
                    companyDropdown.setPadding(dp(16), dp(8), dp(16), dp(8));
                    companyDropdown.setAdapter(new ArrayAdapter<>(this,
                            android.R.layout.simple_spinner_dropdown_item, names));
                    new AlertDialog.Builder(this)
                            .setTitle("Select Company")
                            .setMessage("Choose a company by name")
                            .setView(companyDropdown)
                            .setPositiveButton("Continue", (dialog, which) -> {
                                int selectedIndex = companyDropdown.getSelectedItemPosition();
                                if (selectedIndex == 0) {
                                    Toast.makeText(this, "Please select a company", Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                DataSnapshot selected = companies.get(selectedIndex - 1);
                                showSelectedCompanyRequest(
                                        selected.getKey(),
                                        names.get(selectedIndex),
                                        selected.child("ownerName").getValue(String.class),
                                        selected.child("address").getValue(String.class),
                                        selected.child("email").getValue(String.class),
                                        user);
                            })
                            .setNegativeButton("Close", null)
                            .show();
                })
                .addOnFailureListener(error -> Toast.makeText(this,
                        "Could not load companies: " + error.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void showSelectedCompanyRequest(String companyId, String companyName, String ownerName,
                                            String address, String email, FirebaseUser user) {
        if (companyId == null) return;
        FirebaseDatabase.getInstance().getReference("companyRequests").child(companyId).child(user.getUid()).get()
                .addOnSuccessListener(existing -> {
                    boolean pending = existing.exists() && "pending".equalsIgnoreCase(existing.child("status").getValue(String.class));
                    String details = "Owner: " + display(ownerName)
                            + "\nAddress: " + display(address)
                            + "\nEmail: " + display(email)
                            + (pending ? "\n\nYour request is waiting for owner approval."
                            : "\n\nRequest access to this company?");
                    AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                            .setTitle(companyName)
                            .setMessage(details);
                    if (pending) {
                        dialog.setPositiveButton("Cancel Request", (d, which) ->
                                FirebaseDatabase.getInstance().getReference("companyRequests").child(companyId).child(user.getUid())
                                        .removeValue().addOnCompleteListener(task -> {
                                            Toast.makeText(this, task.isSuccessful() ? "Request cancelled" : "Could not cancel request",
                                                    Toast.LENGTH_SHORT).show();
                                            loadMyPendingRequests();
                                        }));
                    } else {
                        dialog.setPositiveButton("Send Request", (d, which) -> {
                            Map<String, Object> request = new HashMap<>();
                            request.put("uid", user.getUid());
                            request.put("name", user.getDisplayName() == null ? "" : user.getDisplayName());
                            request.put("email", user.getEmail() == null ? "" : user.getEmail());
                            request.put("status", "pending");
                            request.put("requestedAt", System.currentTimeMillis());
                            FirebaseDatabase.getInstance().getReference("companyRequests").child(companyId)
                                    .child(user.getUid()).setValue(request).addOnCompleteListener(task -> {
                                        Toast.makeText(this, task.isSuccessful() ? "Request sent to the company owner" : "Could not send request",
                                                Toast.LENGTH_LONG).show();
                                        loadMyPendingRequests();
                                    });
                        });
                    }
                    dialog.setNegativeButton("Back", null).show();
                })
                .addOnFailureListener(error -> Toast.makeText(this,
                        "Could not check request status: " + error.getMessage(), Toast.LENGTH_LONG).show());
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private String display(String value) {
        return value == null || value.trim().isEmpty() ? "—" : value;
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUserCompanies();
        loadMyPendingRequests();
    }

    private void loadMyPendingRequests() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || tvPendingRequests == null) return;
        FirebaseDatabase.getInstance().getReference("companyDirectory").get()
                .addOnSuccessListener(directory -> {
                    List<DataSnapshot> companies = new ArrayList<>();
                    for (DataSnapshot company : directory.getChildren()) companies.add(company);
                    if (companies.isEmpty()) {
                        tvPendingRequests.setVisibility(View.GONE);
                        return;
                    }
                    List<String> pendingNames = new ArrayList<>();
                    int[] completed = {0};
                    for (DataSnapshot company : companies) {
                        String companyId = company.getKey();
                        if (companyId == null) {
                            completed[0]++;
                            finishPendingRequestLoad(completed[0], companies.size(), pendingNames);
                            continue;
                        }
                        FirebaseDatabase.getInstance().getReference("companyRequests").child(companyId)
                                .child(user.getUid()).get().addOnCompleteListener(task -> {
                                    if (task.isSuccessful() && task.getResult() != null
                                            && "pending".equalsIgnoreCase(task.getResult().child("status").getValue(String.class))) {
                                        String name = company.child("companyName").getValue(String.class);
                                        if (name != null && !name.trim().isEmpty()) pendingNames.add(name);
                                    }
                                    completed[0]++;
                                    finishPendingRequestLoad(completed[0], companies.size(), pendingNames);
                                });
                    }
                })
                .addOnFailureListener(error -> tvPendingRequests.setVisibility(View.GONE));
    }

    private void finishPendingRequestLoad(int completed, int total, List<String> pendingNames) {
        if (completed < total) return;
        if (pendingNames.isEmpty()) {
            tvPendingRequests.setVisibility(View.GONE);
            return;
        }
        tvPendingRequests.setText("Pending access requests:\n• " + android.text.TextUtils.join("\n• ", pendingNames));
        tvPendingRequests.setVisibility(View.VISIBLE);
    }

    private void loadUserCompanies() {
        progressBar.setVisibility(View.VISIBLE);
        tvStatus.setVisibility(View.GONE);

        CompanyManager.getInstance().fetchUserCompanies(this, new CompanyManager.CompanyFetchCallback() {
            @Override
            public void onResult(List<Company> companies) {
                progressBar.setVisibility(View.GONE);
                if (companies.isEmpty()) {
                    tvStatus.setText("No companies found. Request access to an existing company or add a new company.");
                    tvStatus.setVisibility(View.VISIBLE);
                    recyclerView.setVisibility(View.GONE);
                } else {
                    tvStatus.setVisibility(View.GONE);
                    recyclerView.setVisibility(View.VISIBLE);
                    adapter.setItems(companies);
                }
            }

            @Override
            public void onError(String error) {
                progressBar.setVisibility(View.GONE);
                tvStatus.setText("Error loading companies: " + error);
                tvStatus.setVisibility(View.VISIBLE);
            }
        });
    }

    private void onCompanySelected(Company company) {
        CompanyManager.getInstance().setActiveCompany(
                this,
                company.getCompanyId(),
                company.getCompanyName(),
                company.getUserRole(),
                company.getOwnerName()
        );
        Toast.makeText(this, "Active Company: " + company.getCompanyName(), Toast.LENGTH_SHORT).show();
        openDashboard();
    }

    private void openDashboard() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        finishAffinity();
        startActivity(intent);
    }

    private static class CompanyAdapter extends RecyclerView.Adapter<CompanyAdapter.ViewHolder> {
        private final List<Company> items;
        private final OnCompanyClickListener listener;

        interface OnCompanyClickListener {
            void onClick(Company company);
        }

        CompanyAdapter(List<Company> items, OnCompanyClickListener listener) {
            this.items = items;
            this.listener = listener;
        }

        void setItems(List<Company> newItems) {
            items.clear();
            items.addAll(newItems);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_company_selection, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Company item = items.get(position);
            holder.tvName.setText(item.getCompanyName());
            holder.tvRole.setText("Role: " + (item.getUserRole() != null ? item.getUserRole() : "Member"));
            holder.itemView.setOnClickListener(v -> listener.onClick(item));
            holder.btnSelect.setOnClickListener(v -> listener.onClick(item));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final TextView tvName, tvRole;
            final MaterialButton btnSelect;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_company_name);
                tvRole = itemView.findViewById(R.id.tv_company_role);
                btnSelect = itemView.findViewById(R.id.btn_select_company);
            }
        }
    }
}
