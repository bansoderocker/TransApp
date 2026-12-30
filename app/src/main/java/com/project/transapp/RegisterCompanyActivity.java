package com.project.transapp;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class RegisterCompanyActivity extends AppCompatActivity {

    private TextInputEditText etCompanyName, etOwnerName, etContactNumber, etEmail, etPassword, etConfirmPassword, etAddress, etGstin;
    private TextInputLayout tilCompanyName, tilOwnerName, tilContactNumber, tilEmail, tilPassword, tilConfirmPassword;
    private MaterialButton btnRegister;
    private TextView tvLoginLink;

    private FirebaseAuth mAuth;
    private final SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register_company);
        SystemBarInsets.apply(this);

        isoFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
        mAuth = FirebaseAuth.getInstance();

        etCompanyName = findViewById(R.id.et_company_name);
        etOwnerName = findViewById(R.id.et_owner_name);
        etContactNumber = findViewById(R.id.et_contact_number);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        etConfirmPassword = findViewById(R.id.et_confirm_password);
        etAddress = findViewById(R.id.et_address);
        etGstin = findViewById(R.id.et_gstin);

        tilCompanyName = findViewById(R.id.til_company_name);
        tilOwnerName = findViewById(R.id.til_owner_name);
        tilContactNumber = findViewById(R.id.til_contact_number);
        tilEmail = findViewById(R.id.til_email);
        tilPassword = findViewById(R.id.til_password);
        tilConfirmPassword = findViewById(R.id.til_confirm_password);

        btnRegister = findViewById(R.id.btn_register);
        tvLoginLink = findViewById(R.id.tv_login_link);

        btnRegister.setOnClickListener(v -> registerCompany());
        tvLoginLink.setOnClickListener(v -> finish());
    }

    private void registerCompany() {
        clearErrors();

        String companyName = etCompanyName.getText() == null ? "" : etCompanyName.getText().toString().trim();
        String ownerName = etOwnerName.getText() == null ? "" : etOwnerName.getText().toString().trim();
        String contactNumber = etContactNumber.getText() == null ? "" : etContactNumber.getText().toString().trim();
        String email = etEmail.getText() == null ? "" : etEmail.getText().toString().trim();
        String password = etPassword.getText() == null ? "" : etPassword.getText().toString();
        String confirmPassword = etConfirmPassword.getText() == null ? "" : etConfirmPassword.getText().toString();
        String address = etAddress.getText() == null ? "" : etAddress.getText().toString().trim();
        String gstin = etGstin.getText() == null ? "" : etGstin.getText().toString().trim();

        boolean valid = true;
        if (companyName.isEmpty()) {
            tilCompanyName.setError("Enter company name");
            valid = false;
        }
        if (ownerName.isEmpty()) {
            tilOwnerName.setError("Enter owner or contact person name");
            valid = false;
        }
        if (contactNumber.isEmpty()) {
            tilContactNumber.setError("Enter contact mobile number");
            valid = false;
        }
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Enter a valid company email address");
            valid = false;
        }
        FirebaseUser signedInUser = mAuth.getCurrentUser();
        if (signedInUser == null) {
            if (password.length() < 6) {
                tilPassword.setError("Password must be at least 6 characters");
                valid = false;
            }
            if (!password.equals(confirmPassword)) {
                tilConfirmPassword.setError("Passwords do not match");
                valid = false;
            }
        }

        if (!valid) return;

        btnRegister.setEnabled(false);
        btnRegister.setText(R.string.registering);

        if (signedInUser != null) {
            String ownerEmail = signedInUser.getEmail() == null ? email : signedInUser.getEmail();
            saveCompanyProfile(signedInUser.getUid(), companyName, ownerName, contactNumber, ownerEmail, address, gstin);
            return;
        }

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, authTask -> {
                    if (authTask.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            saveCompanyProfile(user.getUid(), companyName, ownerName, contactNumber, email, address, gstin);
                        } else {
                            btnRegister.setEnabled(true);
                            btnRegister.setText("Register Company");
                            Toast.makeText(this, "Registration failed", Toast.LENGTH_LONG).show();
                        }
                    } else {
                        btnRegister.setEnabled(true);
                        btnRegister.setText("Register Company");
                        Exception exc = authTask.getException();
                        String errorMsg = exc != null ? exc.getLocalizedMessage() : "Registration failed";
                        Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void saveCompanyProfile(String userId, String companyName, String ownerName, String contactNumber,
                                    String email, String address, String gstin) {
        DatabaseReference db = FirebaseDatabase.getInstance().getReference();
        String companyId = db.child("owners").push().getKey();

        if (companyId == null) {
            btnRegister.setEnabled(true);
            btnRegister.setText("Register Company");
            Toast.makeText(this, "Failed to generate company ID", Toast.LENGTH_SHORT).show();
            return;
        }

        // Sequential Step 1: Write owners/{companyId} = userId
        db.child("owners").child(companyId).setValue(userId).addOnCompleteListener(step1Task -> {
            if (!step1Task.isSuccessful()) {
                handleRegistrationError("Failed to set company owner");
                return;
            }

            // Sequential Step 2: Write members/{companyId}/{userId} = {name, email, phone, role}
            Map<String, Object> memberData = new HashMap<>();
            memberData.put("name", ownerName);
            memberData.put("email", email);
            memberData.put("phone", contactNumber);
            memberData.put("role", "Owner");

            db.child("members").child(companyId).child(userId).setValue(memberData).addOnCompleteListener(step2Task -> {
                if (!step2Task.isSuccessful()) {
                    handleRegistrationError("Failed to set company member");
                    return;
                }

                // Sequential Step 3: Write userCompanies/{userId}/{companyId} = true
                db.child("userCompanies").child(userId).child(companyId).setValue(true).addOnCompleteListener(step3Task -> {
                    if (!step3Task.isSuccessful()) {
                        handleRegistrationError("Failed to link company to user");
                        return;
                    }

                    // Sequential Step 4: Write companies/{companyId}/profile = companyProfile
                    Map<String, Object> companyProfile = new HashMap<>();
                    companyProfile.put("companyId", companyId);
                    companyProfile.put("ownerUid", userId);
                    companyProfile.put("companyName", companyName);
                    companyProfile.put("ownerName", ownerName);
                    companyProfile.put("contactNumber", contactNumber);
                    companyProfile.put("email", email);
                    companyProfile.put("address", address);
                    companyProfile.put("gstin", gstin);
                    companyProfile.put("createdOn", isoFormat.format(new Date()));

                    db.child("companies").child(companyId).child("profile").setValue(companyProfile).addOnCompleteListener(step4Task -> {
                        btnRegister.setEnabled(true);
                        btnRegister.setText("Register Company");
                        if (step4Task.isSuccessful()) {
                            Map<String, Object> directoryEntry = new HashMap<>();
                            directoryEntry.put("companyName", companyName);
                            directoryEntry.put("ownerName", ownerName);
                            directoryEntry.put("address", address);
                            directoryEntry.put("email", email);
                            db.child("companyDirectory").child(companyId).setValue(directoryEntry);
                            CompanyManager.getInstance().setActiveCompany(this, companyId, companyName, "Owner", userId);
                            Toast.makeText(this, "Company registered successfully", Toast.LENGTH_SHORT).show();
                            openDashboard();
                        } else {
                            handleRegistrationError("Failed to save company profile");
                        }
                    });
                });
            });
        });
    }

    private void handleRegistrationError(String errorMsg) {
        btnRegister.setEnabled(true);
        btnRegister.setText("Register Company");
        Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show();
    }

    private void clearErrors() {
        tilCompanyName.setError(null);
        tilOwnerName.setError(null);
        tilContactNumber.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);
    }

    private void openDashboard() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }
}
