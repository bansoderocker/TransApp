package com.project.transapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;

public class MasterFragment extends Fragment {

    private FirebaseAuth mAuth;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_master, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mAuth = FirebaseAuth.getInstance();
        Button signOutButton = view.findViewById(R.id.btn_sign_out);
        if (signOutButton != null) {
            signOutButton.setOnClickListener(v -> {
                CompanyManager.getInstance().clearActiveCompany(requireContext());
                mAuth.signOut();
                openLogin();
            });
        }

        View btnInfoIcon = view.findViewById(R.id.btn_info_icon);
        if (btnInfoIcon != null) {
            btnInfoIcon.setOnClickListener(v -> startActivity(new Intent(requireContext(), InformationActivity.class)));
        }

        View membersCard = view.findViewById(R.id.card_company_members);
        if (membersCard != null) {
            membersCard.setOnClickListener(v -> startActivity(new Intent(requireContext(), MembersActivity.class)));
        }

        // Initialize Click Listeners for Master Module Grid Items (8 modules)
        setClickListener(view, R.id.title1, R.id.layout1);
/*
        setClickListener(view, R.id.title2, R.id.layout2);
*/
        setClickListener(view, R.id.title3, R.id.layout3);
        setClickListener(view, R.id.title4, R.id.layout4);
/*
        setClickListener(view, R.id.title5, R.id.layout5);
*/
        setClickListener(view, R.id.title6, R.id.layout6);
        setClickListener(view, R.id.title7, R.id.layout7);
        setClickListener(view, R.id.title8, R.id.layout8);
    }

    private void openLogin() {
        Intent intent = new Intent(requireContext(), LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        if (getActivity() != null) {
            getActivity().finish();
        }
    }

    private void setClickListener(View root, int textViewId, int layoutId) {
        TextView textView = root.findViewById(textViewId);
        View layout = root.findViewById(layoutId);

        if (layout != null && textView != null) {
            layout.setOnClickListener(v -> {
                String category = textView.getText().toString();
                redirectToAnotherActivity(category);
            });
        }
    }

    private void redirectToAnotherActivity(String category) {
        Intent intent;
        switch (category) {
            case "SMS Logs":
                intent = new Intent(requireContext(), SmsLogsActivity.class);
                break;
            case "Logs":
                intent = new Intent(requireContext(), AppLogsActivity.class);
                break;
            case "Bank Transaction":
            case "Transaction":
                intent = new Intent(requireContext(), BankTransactionActivity.class);
                break;
            case "Party":
                intent = new Intent(requireContext(), PartyActivity.class);
                break;
            case "Proprietor":
            case "Propriter":
                intent = new Intent(requireContext(), ProprietorActivity.class);
                break;
            case "Driver":
                intent = new Intent(requireContext(), DriverActivity.class);
                break;
            case "Truck":
                intent = new Intent(requireContext(), TruckActivity.class);
                break;
            case "Expense":
                intent = new Intent(requireContext(), ExpenseActivity.class);
                break;
            case "Location":
                intent = new Intent(requireContext(), LocationActivity.class);
                break;
            case "View Bill":
                intent = new Intent(requireContext(), ViewBillActivity.class);
                break;
            case "App Guide & Module Info":
            case "App Guide":
            case "Guide":
                intent = new Intent(requireContext(), InformationActivity.class);
                break;
            default:
                return;
        }
        intent.putExtra("category", category);
        startActivity(intent);
    }
}
