package com.example.ride_sharing;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public class RegisterActivity extends AppCompatActivity {
    private EditText etName, etEmail, etPassword, etPhone, etVehicleNumber;
    private RadioGroup rgUserType;
    private Button btnRegister;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etPhone = findViewById(R.id.etPhone);
        etVehicleNumber = findViewById(R.id.abc);
        rgUserType = findViewById(R.id.rgUserType);
        btnRegister = findViewById(R.id.btnRegister);

        rgUserType.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbDriver) {
                etVehicleNumber.setVisibility(android.view.View.VISIBLE);
            } else {
                etVehicleNumber.setVisibility(android.view.View.GONE);
            }
        });

        btnRegister.setOnClickListener(v -> registerUser());
    }

    private void registerUser() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();

        int selectedId = rgUserType.getCheckedRadioButtonId();
        RadioButton radioButton = findViewById(selectedId);
        String userType = radioButton.getText().toString().toLowerCase(); // "rider" or "driver"

        String vehicleNumber = "";
        if (userType.equals("driver")) {
            vehicleNumber = etVehicleNumber.getText().toString().trim();
            if (vehicleNumber.isEmpty()) {
                Toast.makeText(this, "Please enter vehicle number", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        if (name.isEmpty() || email.isEmpty() || password.isEmpty() || phone.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        final String finalVehicleNumber = vehicleNumber;
        final String finalUserType = userType;

        // Step 1: Create Firebase Auth user
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        // Step 2: Get UID
                        String userId = mAuth.getCurrentUser().getUid();

                        // Step 3: Create Firestore document
                        Map<String, Object> user = new HashMap<>();
                        user.put("name", name);
                        user.put("email", email);
                        user.put("phone", phone);
                        user.put("userType", finalUserType);
                        user.put("userId", userId);

                        if (finalUserType.equals("driver")) {
                            user.put("vehicleNumber", finalVehicleNumber);
                            user.put("rating", 5.0);
                            user.put("available", false); // Driver starts as offline
                        }

                        // Initialize currentLocation as empty map
                        Map<String, Object> emptyLocation = new HashMap<>();
                        emptyLocation.put("latitude", 0.0);
                        emptyLocation.put("longitude", 0.0);
                        emptyLocation.put("timestamp", 0L);
                        user.put("currentLocation", emptyLocation);

                        // Step 4: Save to Firestore
                        db.collection("users").document(userId).set(user)
                                .addOnSuccessListener(aVoid -> {
                                    Toast.makeText(RegisterActivity.this, "Registration Successful!", Toast.LENGTH_SHORT).show();
                                    // Go to appropriate activity based on role
                                    navigateToApp(finalUserType);
                                })
                                .addOnFailureListener(e -> {
                                    Toast.makeText(RegisterActivity.this, "Failed to save user data: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                });
                    } else {
                        Toast.makeText(RegisterActivity.this, "Registration Failed: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void navigateToApp(String userType) {
        Intent intent;
        if (userType.equals("rider")) {
            intent = new Intent(RegisterActivity.this, RiderActivity.class);
        } else {
            intent = new Intent(RegisterActivity.this, DriverActivity.class);
        }
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}