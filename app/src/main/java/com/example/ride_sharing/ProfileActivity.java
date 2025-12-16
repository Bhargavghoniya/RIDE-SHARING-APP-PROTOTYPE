package com.example.ride_sharing;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class ProfileActivity extends AppCompatActivity {
    private TextView tvName, tvEmail, tvPhone, tvUserType, tvVehicle, tvRating;
    private Button btnClose;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        tvName = findViewById(R.id.tvName);
        tvEmail = findViewById(R.id.tvEmail);
        tvPhone = findViewById(R.id.tvPhone);
        tvUserType = findViewById(R.id.tvUserType);
        tvVehicle = findViewById(R.id.tvVehicle);
        tvRating = findViewById(R.id.tvRating);
        btnClose = findViewById(R.id.btnClose);

        String userType = getIntent().getStringExtra("userType");

        loadProfile(userType);

        btnClose.setOnClickListener(v -> finish());
    }

    private void loadProfile(String userType) {
        String userId = mAuth.getCurrentUser().getUid();

        db.collection("users").document(userId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        String name = documentSnapshot.getString("name");
                        String email = documentSnapshot.getString("email");
                        String phone = documentSnapshot.getString("phone");
                        String type = documentSnapshot.getString("userType");

                        tvName.setText("Name: " + name);
                        tvEmail.setText("Email: " + email);
                        tvPhone.setText("Phone: " + phone);
                        tvUserType.setText("Role: " + type);

                        if ("Driver".equals(type)) {
                            String vehicle = documentSnapshot.getString("vehicleNumber");
                            Double rating = documentSnapshot.getDouble("rating");

                            tvVehicle.setVisibility(android.view.View.VISIBLE);
                            tvRating.setVisibility(android.view.View.VISIBLE);

                            tvVehicle.setText("Vehicle: " + vehicle);
                            tvRating.setText("Rating: " + rating + " ⭐");
                        } else {
                            tvVehicle.setVisibility(android.view.View.GONE);
                            tvRating.setVisibility(android.view.View.GONE);
                        }
                    }
                });
    }
}