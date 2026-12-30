package com.project.transapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.button.MaterialButtonToggleGroup;

public class TransactionActivity extends AppCompatActivity {

    private ViewPager2 viewPager;
    private MaterialButtonToggleGroup toggleGroup;
    private TransactionPagerAdapter pagerAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transaction);
        SystemBarInsets.apply(this);
        View bottomNavigationContainer = findViewById(R.id.bottom_navigation_container);
        ViewCompat.setOnApplyWindowInsetsListener(bottomNavigationContainer, (view, windowInsets) -> {
            int navigationInset = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            int baseMargin = (int) (12 * getResources().getDisplayMetrics().density + 0.5f);
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
            int bottomMargin = baseMargin + navigationInset;
            if (params.bottomMargin != bottomMargin) {
                params.bottomMargin = bottomMargin;
                view.setLayoutParams(params);
            }
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(bottomNavigationContainer);
        CompanyManager.getInstance().showCompanyBanner(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        toggleGroup = findViewById(R.id.toggle_group);
        viewPager = findViewById(R.id.view_pager);

        pagerAdapter = new TransactionPagerAdapter(this);
        viewPager.setAdapter(pagerAdapter);

        toggleGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                if (checkedId == R.id.btn_sms_logs) {
                    viewPager.setCurrentItem(0, true);
                } else if (checkedId == R.id.btn_bank_tx) {
                    viewPager.setCurrentItem(1, true);
                }
            }
        });

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                if (position == 0) {
                    toggleGroup.check(R.id.btn_sms_logs);
                } else {
                    toggleGroup.check(R.id.btn_bank_tx);
                }
            }
        });

        com.google.android.material.bottomnavigation.BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);
        if (bottomNav != null) {
            bottomNav.setSelectedItemId(R.id.nav_transaction);
            bottomNav.setOnItemSelectedListener(item -> {
                int itemId = item.getItemId();
                if (itemId == R.id.nav_transaction) {
                    return true;
                } else if (itemId == R.id.nav_view_bill) {
                    startActivity(new Intent(this, ViewBillActivity.class));
                    finish();
                    return true;
                } else if (itemId == R.id.nav_master) {
                    startActivity(new Intent(this, MainActivity.class));
                    finish();
                    return true;
                }
                return false;
            });
        }

        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent != null && intent.getBooleanExtra("AUTO_OPEN_FORM", false)) {
            String date = intent.getStringExtra("EXTRA_DATE");
            String amount = intent.getStringExtra("EXTRA_AMOUNT");
            String ref = intent.getStringExtra("EXTRA_TRANSACTION_REF");
            String smsBody = intent.getStringExtra("EXTRA_SMS_BODY");
            switchToBankTransaction(date, amount, ref, smsBody);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resetToSmsTab();
    }

    public void resetToSmsTab() {
        if (viewPager != null) {
            viewPager.setCurrentItem(0, false);
            viewPager.post(() -> {
                if (viewPager != null) {
                    viewPager.setCurrentItem(0, false);
                }
            });
        }
        if (toggleGroup != null) {
            toggleGroup.check(R.id.btn_sms_logs);
        }
        BankTransactionFragment fragment = getBankTransactionFragment();
        if (fragment != null) {
            fragment.resetForm();
        }
    }

    public BankTransactionFragment getBankTransactionFragment() {
        if (pagerAdapter != null && pagerAdapter.getBankTransactionFragment() != null) {
            return pagerAdapter.getBankTransactionFragment();
        }
        for (Fragment fragment : getSupportFragmentManager().getFragments()) {
            if (fragment instanceof BankTransactionFragment) {
                return (BankTransactionFragment) fragment;
            }
        }
        return null;
    }

    public void switchToBankTransaction(String date, String amount, String remark) {
        switchToBankTransaction(date, amount, "", "");
    }

    public void switchToBankTransaction(String date, String amount, String transactionRef, String smsBody) {
        switchToBankTransaction(date, amount, transactionRef, smsBody, "", null);
    }

    public void switchToBankTransaction(String date, String amount, String transactionRef, String smsBody,
                                        String smsId, String transactionKey) {
        switchToBankTransaction(date, amount, transactionRef, smsBody, smsId, transactionKey, null, null, "");
    }

    public void switchToBankTransaction(String date, String amount, String transactionRef, String smsBody,
                                        String smsId, String transactionKey, String proprietorId,
                                        String partyId, String remark) {
        viewPager.setCurrentItem(1, true);
        viewPager.post(() -> {
            BankTransactionFragment fragment = getBankTransactionFragment();
            if (fragment != null) {
                fragment.prefillForm(date, amount, transactionRef, smsBody, smsId, transactionKey,
                        proprietorId, partyId, remark);
            }
        });
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private static class TransactionPagerAdapter extends FragmentStateAdapter {
        private SmsLogsFragment smsLogsFragment;
        private BankTransactionFragment bankTransactionFragment;

        public TransactionPagerAdapter(@NonNull FragmentActivity fragmentActivity) {
            super(fragmentActivity);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            if (position == 0) {
                smsLogsFragment = new SmsLogsFragment();
                return smsLogsFragment;
            } else {
                bankTransactionFragment = new BankTransactionFragment();
                return bankTransactionFragment;
            }
        }

        @Override
        public int getItemCount() {
            return 2;
        }

        public BankTransactionFragment getBankTransactionFragment() {
            return bankTransactionFragment;
        }
    }
}
