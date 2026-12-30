package com.project.transapp;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.button.MaterialButtonToggleGroup;

public class TransactionFragment extends Fragment {

    private ViewPager2 viewPager;
    private MaterialButtonToggleGroup toggleGroup;
    private TransactionPagerAdapter pagerAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_transaction, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        toggleGroup = view.findViewById(R.id.toggle_group);
        viewPager = view.findViewById(R.id.view_pager);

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
    }

    public void switchToBankTransaction(String date, String amount, String remark) {
        switchToBankTransaction(date, amount, "", "");
    }

    public void switchToBankTransaction(String date, String amount, String transactionRef, String smsBody) {
        if (viewPager != null && pagerAdapter != null) {
            viewPager.setCurrentItem(1, true);
            viewPager.post(() -> {
                BankTransactionFragment fragment = pagerAdapter.getBankTransactionFragment();
                if (fragment != null) {
                    fragment.prefillForm(date, amount, transactionRef, smsBody);
                }
            });
        }
    }

    private static class TransactionPagerAdapter extends FragmentStateAdapter {
        private BankTransactionFragment bankTransactionFragment;

        public TransactionPagerAdapter(@NonNull Fragment fragment) {
            super(fragment);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            if (position == 0) {
                return new SmsLogsFragment();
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
