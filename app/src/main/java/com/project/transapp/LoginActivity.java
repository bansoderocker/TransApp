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
        if (mAuth.getCurrentUser() != null) {
            openDashboard();
            return;
        }

        setContentView(R.layout.activity_login);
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
                        openDashboard();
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
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }
}