package com.project.transapp;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;


public class MainActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mAuth = FirebaseAuth.getInstance();
        if (mAuth.getCurrentUser() == null) {
            openLogin();
            return;
        }

        setContentView(R.layout.activity_main);

        FirebaseUser user = mAuth.getCurrentUser();
        TextView signedInUser = findViewById(R.id.dashboard_email);
        signedInUser.setText(user != null && user.getEmail() != null ? user.getEmail() : "");
        Button signOutButton = findViewById(R.id.btn_sign_out);
        signOutButton.setOnClickListener(v -> {
            mAuth.signOut();
            openLogin();
        });

        // Initialize Click Listeners for Each Card/Layout (9 items)
        setClickListener(R.id.title1, R.id.layout1);
        setClickListener(R.id.title2, R.id.layout2);
        setClickListener(R.id.title3, R.id.layout3);
        setClickListener(R.id.title4, R.id.layout4);
        setClickListener(R.id.title5, R.id.layout5);
        setClickListener(R.id.title6, R.id.layout6);
        setClickListener(R.id.title7, R.id.layout7);
        setClickListener(R.id.title8, R.id.layout8);
        setClickListener(R.id.title9, R.id.layout9);
        setClickListener(R.id.title10, R.id.layout10);
        setClickListener(R.id.title11, R.id.layout11);
    }

    private void openLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    private void setClickListener(int textViewId, int layoutId) {
        TextView textView = findViewById(textViewId);
        View layout = findViewById(layoutId);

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
                intent = new Intent(this, SmsLogsActivity.class);
                break;
            case "Logs":
                intent = new Intent(this, AppLogsActivity.class);
                break;
            case "Bank Transaction":
                intent = new Intent(this, BankTransactionActivity.class);
                break;
            case "Party":
                intent = new Intent(this, PartyActivity.class);
                break;
            case "Proprietor":
            case "Propriter":
                intent = new Intent(this, ProprietorActivity.class);
                break;
            case "Driver":
                intent = new Intent(this, DriverActivity.class);
                break;
            case "Truck":
                intent = new Intent(this, TruckActivity.class);
                break;
            case "Expense":
                intent = new Intent(this, ExpenseActivity.class);
                break;
            case "Location":
                intent = new Intent(this, LocationActivity.class);
                break;
            case "View Bill":
                intent = new Intent(this, ViewBillActivity.class);
                break;
            default:
                return;
        }
        intent.putExtra("category", category);
        startActivity(intent);
    }
}
