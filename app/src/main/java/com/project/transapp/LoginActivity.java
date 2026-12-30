package com.project.transapp;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

public class LoginActivity extends AppCompatActivity {

    private EditText txtEmail;
    private EditText txtPass;
    private Button btnLogin;
    private CheckBox passwordToggle;
    private TextView forgetpass;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mAuth = FirebaseAuth.getInstance();

        setContentView(R.layout.activity_login);
        SystemBarInsets.apply(this);
        txtEmail = findViewById(R.id.txtEmail);
        txtPass = findViewById(R.id.txtPass);
        btnLogin = findViewById(R.id.btn_login);
        passwordToggle = findViewById(R.id.password_toggle);
        forgetpass = findViewById(R.id.forgetpass);

        passwordToggle.setOnCheckedChangeListener((buttonView, isChecked) -> {
            int selection = txtPass.getSelectionStart();
            txtPass.setInputType(InputType.TYPE_CLASS_TEXT
                    | (isChecked
                    ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            txtPass.setSelection(Math.max(selection, 0));
        });

        btnLogin.setOnClickListener(v -> signIn());
        forgetpass.setOnClickListener(v -> sendPasswordReset());

        TextView tvRegisterCompany = findViewById(R.id.tv_register_company);
        if (tvRegisterCompany != null) {
            tvRegisterCompany.setOnClickListener(v -> {
                startActivity(new Intent(this, RegisterCompanyActivity.class));
            });
        }

        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            checkAccountStatus(currentUser);
        }
    }

    private void signIn() {
        String email = txtEmail.getText().toString().trim();
        String password = txtPass.getText().toString();

        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            txtEmail.setError(getString(R.string.error_valid_email));
            txtEmail.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            txtPass.setError(getString(R.string.error_password_required));
            txtPass.requestFocus();
            return;
        }

        btnLogin.setEnabled(false);
        btnLogin.setText(R.string.signing_in);
        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    btnLogin.setEnabled(true);
                    btnLogin.setText(R.string.login);
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) checkAccountStatus(user);
                    } else {
                        Exception exception = task.getException();
                        String message = exception != null
                                ? exception.getLocalizedMessage()
                                : getString(R.string.error_sign_in);
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void sendPasswordReset() {
        String email = txtEmail.getText().toString().trim();
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            txtEmail.setError(getString(R.string.error_valid_email));
            txtEmail.requestFocus();
            return;
        }

        forgetpass.setEnabled(false);
        mAuth.sendPasswordResetEmail(email).addOnCompleteListener(this, task -> {
            forgetpass.setEnabled(true);
            int messageId = task.isSuccessful()
                    ? R.string.password_reset_sent
                    : R.string.error_password_reset;
            Toast.makeText(this, messageId, Toast.LENGTH_LONG).show();
        });
    }

    private void openDashboard() {
        CompanyManager.getInstance().init(this);
        CompanyManager.getInstance().fetchUserCompanies(this, new CompanyManager.CompanyFetchCallback() {
            @Override
            public void onResult(java.util.List<com.project.transapp.Model.Company> companies) {
                if (companies.isEmpty()) {
                    Intent intent = new Intent(LoginActivity.this, CompanySelectionActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                    finish();
                } else if (companies.size() == 1) {
                    com.project.transapp.Model.Company single = companies.get(0);
                    CompanyManager.getInstance().setActiveCompany(
                            LoginActivity.this,
                            single.getCompanyId(),
                            single.getCompanyName(),
                            single.getUserRole(),
                            single.getOwnerName()
                    );
                    Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                    finish();
                } else {
                    String activeId = CompanyManager.getInstance().getActiveCompanyId();
                    boolean validActive = false;
                    for (com.project.transapp.Model.Company c : companies) {
                        if (c.getCompanyId().equals(activeId)) {
                            validActive = true;
                            CompanyManager.getInstance().setActiveCompany(
                                    LoginActivity.this,
                                    c.getCompanyId(),
                                    c.getCompanyName(),
                                    c.getUserRole(),
                                    c.getOwnerName()
                            );
                            break;
                        }
                    }

                    Intent intent = new Intent(LoginActivity.this, validActive ? MainActivity.class : CompanySelectionActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                    finish();
                }
            }

            @Override
            public void onError(String error) {
                Intent intent = new Intent(LoginActivity.this, CompanySelectionActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                finish();
            }
        });
    }

    private void checkAccountStatus(FirebaseUser user) {
        btnLogin.setEnabled(false);
        FirebaseDatabase.getInstance().getReference("accountStatus").child(user.getUid()).get()
                .addOnCompleteListener(task -> {
                    btnLogin.setEnabled(true);
                    if (!task.isSuccessful()) {
                        mAuth.signOut();
                        CompanyManager.getInstance().clearActiveCompany(this);
                        Toast.makeText(this, "Could not verify account status. Please try again.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    String status = task.getResult() == null ? null : task.getResult().child("status").getValue(String.class);
                    if ("deleted".equalsIgnoreCase(status)) {
                        mAuth.signOut();
                        CompanyManager.getInstance().clearActiveCompany(this);
                        Toast.makeText(this, "This account has been deleted.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    openDashboard();
                });
    }
}
