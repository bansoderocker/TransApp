package com.project.transapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class InformationActivity extends AppCompatActivity {

    public static class ModuleInfo {
        final String tag;
        final String name;
        final String category;
        final String purpose;
        final String keyFeature;
        final Class<?> targetActivity;

        public ModuleInfo(String tag, String name, String category, String purpose, String keyFeature, Class<?> targetActivity) {
            this.tag = tag;
            this.name = name;
            this.category = category;
            this.purpose = purpose;
            this.keyFeature = keyFeature;
            this.targetActivity = targetActivity;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_information);
        SystemBarInsets.apply(this);
        CompanyManager.getInstance().showCompanyBanner(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        TextView appVersion = findViewById(R.id.tv_app_version);
        try {
            android.content.pm.PackageInfo packageInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
            appVersion.setText("Version " + packageInfo.versionName + " (" + packageInfo.versionCode + ")");
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            appVersion.setVisibility(View.GONE);
        }

        RecyclerView recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        List<ModuleInfo> modules = getModuleList();
        ModuleAdapter adapter = new ModuleAdapter(modules, info -> {
            Intent intent = new Intent(this, info.targetActivity);
            startActivity(intent);
        });
        recyclerView.setAdapter(adapter);
    }

    private List<ModuleInfo> getModuleList() {
        List<ModuleInfo> list = new ArrayList<>();

        list.add(new ModuleInfo(
                "SMS",
                "SMS Logs",
                "Messages & Money",
                "Reads bank SMS notifications on your device and automatically categorizes Credit and Debit transactions.",
                "Tap any Credit SMS card to launch and auto-fill a new Bank Transaction entry instantly.",
                SmsLogsActivity.class
        ));

        list.add(new ModuleInfo(
                "BANK",
                "Bank Transaction",
                "Messages & Money",
                "Records and manages financial bank payments received from Parties and allocated to Proprietors.",
                "Tracks exact payment dates, amounts, party names, proprietors, and custom transaction notes.",
                BankTransactionActivity.class
        ));

        list.add(new ModuleInfo(
                "PTY",
                "Party",
                "People & Customers",
                "Maintains customer and client profiles for transport bookings and accounts.",
                "Store party names, ledger page numbers, and custom account remarks.",
                PartyActivity.class
        ));

        list.add(new ModuleInfo(
                "PRP",
                "Proprietor",
                "People & Owners",
                "Manages business owner and proprietor directory records.",
                "Save proprietor names, phone contact numbers, and office addresses.",
                ProprietorActivity.class
        ));

        list.add(new ModuleInfo(
                "DRV",
                "Driver",
                "Fleet Management",
                "Stores transport driver profiles and licensing credentials.",
                "Includes a 1-tap copy button to quickly share driver details via messaging apps.",
                DriverActivity.class
        ));

        list.add(new ModuleInfo(
                "TRK",
                "Truck",
                "Fleet Management",
                "Manages transport vehicles and logistics truck inventory.",
                "Classifies vehicles as Self-Owned or External, with remarks and edit history.",
                TruckActivity.class
        ));

        list.add(new ModuleInfo(
                "EXP",
                "Expense",
                "Operations & Finance",
                "Tracks operational spending and classifies expense categories.",
                "Categorizes payments as Credit or Debit for transparent financial accounting.",
                ExpenseActivity.class
        ));

        list.add(new ModuleInfo(
                "BIL",
                "View Bill / Bill Entry",
                "Operations & Billing",
                "Generates, searches, and reviews transport bills and trip particulars.",
                "Filter bills by Party, Truck, or Proprietor with easy export and review options.",
                ViewBillActivity.class
        ));

        list.add(new ModuleInfo(
                "LOC",
                "Location",
                "Route & GPS",
                "Tracks GPS trip route locations and destination coordinates.",
                "Records route location waypoints for real-time logistics monitoring.",
                LocationActivity.class
        ));

        list.add(new ModuleInfo(
                "LOG",
                "Logs",
                "System & Diagnostics",
                "Provides system activity logs and execution history.",
                "Monitors background operations, timestamps, and error diagnostics for troubleshooting.",
                AppLogsActivity.class
        ));

        return list;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private interface OnModuleClickListener {
        void onModuleClick(ModuleInfo info);
    }

    private static class ModuleAdapter extends RecyclerView.Adapter<ModuleAdapter.VH> {
        private final List<ModuleInfo> list;
        private final OnModuleClickListener listener;

        ModuleAdapter(List<ModuleInfo> list, OnModuleClickListener listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_info_module, parent, false);
            return new VH(view);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ModuleInfo info = list.get(position);
            holder.tvTag.setText(info.tag);
            holder.tvName.setText(info.name);
            holder.tvCategory.setText(info.category);
            holder.tvPurpose.setText(info.purpose);
            holder.tvKeyFeature.setText(info.keyFeature);

            holder.btnOpen.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onModuleClick(info);
                }
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvTag, tvName, tvCategory, tvPurpose, tvKeyFeature;
            final MaterialButton btnOpen;

            VH(@NonNull View itemView) {
                super(itemView);
                tvTag = itemView.findViewById(R.id.tv_tag);
                tvName = itemView.findViewById(R.id.tv_module_name);
                tvCategory = itemView.findViewById(R.id.tv_category);
                tvPurpose = itemView.findViewById(R.id.tv_purpose);
                tvKeyFeature = itemView.findViewById(R.id.tv_key_feature);
                btnOpen = itemView.findViewById(R.id.btn_open_module);
            }
        }
    }
}
