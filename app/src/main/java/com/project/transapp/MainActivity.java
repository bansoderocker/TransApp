package com.project.transapp;

import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private BottomNavigationView bottomNav;

    private final Fragment masterFragment = new MasterFragment();
    private final Fragment transactionFragment = new TransactionFragment();
    private final Fragment viewBillFragment = new ViewBillFragment();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mAuth = FirebaseAuth.getInstance();
        if (mAuth.getCurrentUser() == null) {
            openLogin();
            return;
        }
        CompanyManager.getInstance().init(this);
        if (!CompanyManager.getInstance().hasActiveCompany()) {
            openLogin();
            return;
        }

        setContentView(R.layout.activity_main);
        SystemBarInsets.apply(this, findViewById(R.id.main_root));
        checkForRequiredUpdate();

        View btnInfoIcon = findViewById(R.id.btn_info_icon);
        if (btnInfoIcon != null) {
            btnInfoIcon.setOnClickListener(v -> startActivity(new Intent(this, InformationActivity.class)));
        }

        View companyProfileIcon = findViewById(R.id.btn_company_profile);
        if (companyProfileIcon != null) {
            companyProfileIcon.setOnClickListener(v -> loadFragment(new CompanyProfileFragment()));
        }

        bottomNav = findViewById(R.id.bottom_navigation);
        if (bottomNav != null) {
            bottomNav.setSelectedItemId(R.id.nav_transaction);
            bottomNav.setOnItemSelectedListener(item -> {
                int itemId = item.getItemId();
                if (itemId == R.id.nav_transaction) {
                    loadFragment(transactionFragment);
                    return true;
                } else if (itemId == R.id.nav_view_bill) {
                    loadFragment(viewBillFragment);
                    return true;
                } else if (itemId == R.id.nav_master) {
                    loadFragment(masterFragment);
                    return true;
                }
                return false;
            });
        }

        if (savedInstanceState == null) {
            loadFragment(transactionFragment);
        }

    }

    private void loadFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
        if (fragment instanceof TransactionFragment) {
            ((TransactionFragment) fragment).resetToSmsTab();
        }
    }

    private void openLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    private void checkForRequiredUpdate() {
        DatabaseReference appInfoRef = FirebaseDatabase.getInstance().getReference("appInfo");
        appInfoRef.get()
                .addOnSuccessListener(snapshot -> {
                    Long stableVersionCode = snapshot.child("stableVersionCode").getValue(Long.class);
                    Boolean forceUpdate = snapshot.child("forceUpdate").getValue(Boolean.class);
                    if (isFinishing() || isDestroyed()) return;
                    if (stableVersionCode == null) {
                        uploadCurrentAppInfo(appInfoRef);
                        return;
                    }

                    int installedVersionCode;
                    try {
                        installedVersionCode = getPackageManager()
                                .getPackageInfo(getPackageName(), 0).versionCode;
                    } catch (Exception ignored) {
                        return;
                    }

                    boolean shouldForceUpdate = forceUpdate == null || forceUpdate;
                    if (shouldForceUpdate && installedVersionCode < stableVersionCode) {
                        showRequiredUpdateDialog();
                    }
                });
    }

    private void uploadCurrentAppInfo(DatabaseReference appInfoRef) {
        try {
            android.content.pm.PackageInfo packageInfo = getPackageManager()
                    .getPackageInfo(getPackageName(), 0);
            Map<String, Object> appInfo = new HashMap<>();
            appInfo.put("appName", getString(R.string.app_name));
            appInfo.put("stableVersion", packageInfo.versionName);
            appInfo.put("stableVersionCode", packageInfo.versionCode);
            appInfo.put("forceUpdate", true);
            appInfoRef.updateChildren(appInfo);
        } catch (Exception ignored) {
            // The normal app flow continues if package metadata cannot be read.
        }
    }

    private void showRequiredUpdateDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Update vTrans")
                .setMessage("A newer stable version is available. Update the app from Google Play to continue.")
                .setCancelable(false)
                .setPositiveButton("Update in Google Play", (dialog, which) -> openPlayStore())
                .show();
    }

    private void openPlayStore() {
        Uri marketUri = Uri.parse("market://details?id=" + getPackageName());
        Intent marketIntent = new Intent(Intent.ACTION_VIEW, marketUri);
        marketIntent.setPackage("com.android.vending");
        try {
            startActivity(marketIntent);
        } catch (ActivityNotFoundException e) {
            Uri webUri = Uri.parse("https://play.google.com/store/apps/details?id=" + getPackageName());
            startActivity(new Intent(Intent.ACTION_VIEW, webUri));
        }
    }
}
