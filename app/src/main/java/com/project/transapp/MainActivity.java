package com.project.transapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;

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
    }

    private void openLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }
}
