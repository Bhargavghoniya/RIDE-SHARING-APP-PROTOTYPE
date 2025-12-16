package com.example.ride_sharing;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;

public class RoleSelectionActivity extends AppCompatActivity {
    private Button btnRider, btnDriver;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_role_selection);

        mAuth = FirebaseAuth.getInstance();

        // Check authentication
        if (mAuth.getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        btnRider = findViewById(R.id.btnRider);
        btnDriver = findViewById(R.id.btnDriver);

        btnRider.setOnClickListener(v -> {
            startActivity(new Intent(RoleSelectionActivity.this, RiderActivity.class));
        });

        btnDriver.setOnClickListener(v -> {
            startActivity(new Intent(RoleSelectionActivity.this, DriverActivity.class));
        });
    }

    @Override
    public void onBackPressed() {
        // Prevent going back to login after successful login
        moveTaskToBack(true);
    }
}