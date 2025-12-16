package com.example.ride_sharing;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public class RiderActivity extends AppCompatActivity implements OnMapReadyCallback {
    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private EditText etPickup, etDestination;
    private Button btnRequestRide, btnProfile, btnSetPickup, btnSetDestination;
    private TextView tvRideStatus, tvDriverInfo, tvInstructions;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private static final int LOCATION_PERMISSION_REQUEST = 1;
    private LatLng pickupLocation, destinationLocation;
    private Marker pickupMarker, destinationMarker, driverMarker;
    private String currentRideId = null;
    private boolean selectingPickup = false;
    private boolean selectingDestination = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Check authentication
        if (mAuth.getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_rider);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Rider Mode");
        }

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        etPickup = findViewById(R.id.etPickup);
        etDestination = findViewById(R.id.etDestination);
        btnSetPickup = findViewById(R.id.btnSetPickup);
        btnSetDestination = findViewById(R.id.btnSetDestination);
        btnRequestRide = findViewById(R.id.btnRequestRide);
        btnProfile = findViewById(R.id.btnProfile);
        tvRideStatus = findViewById(R.id.tvRideStatus);
        tvDriverInfo = findViewById(R.id.tvDriverInfo);
        tvInstructions = findViewById(R.id.tvInstructions);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        btnSetPickup.setOnClickListener(v -> {
            selectingPickup = true;
            selectingDestination = false;
            tvInstructions.setText("📍 Tap on map to set PICKUP location");
            tvInstructions.setVisibility(View.VISIBLE);
            Toast.makeText(this, "Tap anywhere on map for pickup", Toast.LENGTH_SHORT).show();
        });

        btnSetDestination.setOnClickListener(v -> {
            selectingPickup = false;
            selectingDestination = true;
            tvInstructions.setText("📍 Tap on map to set DESTINATION");
            tvInstructions.setVisibility(View.VISIBLE);
            Toast.makeText(this, "Tap anywhere on map for destination", Toast.LENGTH_SHORT).show();
        });

        btnRequestRide.setOnClickListener(v -> requestRide());
        btnProfile.setOnClickListener(v -> showProfile());

        setupLocationUpdates();
        checkActiveRide();
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST);
            return;
        }

        mMap.setMyLocationEnabled(true);
        getCurrentLocation();

        // Map click listener for manual selection
        mMap.setOnMapClickListener(latLng -> {
            if (selectingPickup) {
                pickupLocation = latLng;
                updatePickupMarker(latLng);
                etPickup.setText(String.format("%.4f, %.4f", latLng.latitude, latLng.longitude));
                selectingPickup = false;
                tvInstructions.setVisibility(View.GONE);
                Toast.makeText(this, "✓ Pickup location set!", Toast.LENGTH_SHORT).show();
            } else if (selectingDestination) {
                destinationLocation = latLng;
                updateDestinationMarker(latLng);
                etDestination.setText(String.format("%.4f, %.4f", latLng.latitude, latLng.longitude));
                selectingDestination = false;
                tvInstructions.setVisibility(View.GONE);
                Toast.makeText(this, "✓ Destination set!", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupLocationUpdates() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {
                if (locationResult != null && locationResult.getLastLocation() != null) {
                    Location location = locationResult.getLastLocation();
                    updateLocationInFirebase(location);
                }
            }
        };
    }

    private void getCurrentLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        LatLng currentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLocation, 15));
                        startLocationUpdates();

                        // Auto-set pickup to current location
                        pickupLocation = currentLocation;
                        updatePickupMarker(currentLocation);
                        etPickup.setText(String.format("%.4f, %.4f", currentLocation.latitude, currentLocation.longitude));
                    } else {
                        requestFreshLocation();
                    }
                });
    }

    private void requestFreshLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        LocationRequest locationRequest = LocationRequest.create()
                .setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY)
                .setNumUpdates(1);

        fusedLocationClient.requestLocationUpdates(locationRequest, new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                if (result != null && result.getLastLocation() != null) {
                    Location loc = result.getLastLocation();
                    LatLng current = new LatLng(loc.getLatitude(), loc.getLongitude());
                    mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(current, 15));

                    pickupLocation = current;
                    updatePickupMarker(current);
                    etPickup.setText(String.format("%.4f, %.4f", current.latitude, current.longitude));

                    startLocationUpdates();
                    fusedLocationClient.removeLocationUpdates(this);
                }
            }
        }, null);
    }

    private void startLocationUpdates() {
        LocationRequest locationRequest = LocationRequest.create()
                .setInterval(5000)
                .setFastestInterval(3000)
                .setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY);

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, null);
    }

    private void updateLocationInFirebase(Location location) {
        if (mAuth.getCurrentUser() == null) return;

        String userId = mAuth.getCurrentUser().getUid();
        Map<String, Object> locationData = new HashMap<>();
        locationData.put("latitude", location.getLatitude());
        locationData.put("longitude", location.getLongitude());
        locationData.put("timestamp", System.currentTimeMillis());

        db.collection("users").document(userId)
                .update("currentLocation", locationData);
    }

    private void updatePickupMarker(LatLng location) {
        if (mMap == null) return;

        if (pickupMarker != null) {
            pickupMarker.remove();
        }

        pickupMarker = mMap.addMarker(new MarkerOptions()
                .position(location)
                .title("Pickup Location")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
    }

    private void updateDestinationMarker(LatLng location) {
        if (mMap == null) return;

        if (destinationMarker != null) {
            destinationMarker.remove();
        }

        destinationMarker = mMap.addMarker(new MarkerOptions()
                .position(location)
                .title("Destination")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
    }

    private void requestRide() {
        if (pickupLocation == null || destinationLocation == null) {
            Toast.makeText(this, "Please set both pickup and destination", Toast.LENGTH_SHORT).show();
            return;
        }

        if (mAuth.getCurrentUser() == null) {
            Toast.makeText(this, "Please login first", Toast.LENGTH_SHORT).show();
            return;
        }

        String userId = mAuth.getCurrentUser().getUid();

        Map<String, Object> ride = new HashMap<>();
        ride.put("riderId", userId);
        ride.put("pickupLat", pickupLocation.latitude);
        ride.put("pickupLng", pickupLocation.longitude);
        ride.put("destLat", destinationLocation.latitude);
        ride.put("destLng", destinationLocation.longitude);
        ride.put("status", "pending");
        ride.put("timestamp", System.currentTimeMillis());

        db.collection("rides").add(ride)
                .addOnSuccessListener(documentReference -> {
                    currentRideId = documentReference.getId();
                    Toast.makeText(RiderActivity.this, "Ride requested successfully!", Toast.LENGTH_SHORT).show();
                    tvRideStatus.setText("Status: Waiting for driver...");
                    listenForDriverAcceptance(currentRideId);
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(RiderActivity.this, "Failed to request ride: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void listenForDriverAcceptance(String rideId) {
        db.collection("rides").document(rideId)
                .addSnapshotListener((snapshot, e) -> {
                    if (e != null || snapshot == null || !snapshot.exists()) return;

                    String status = snapshot.getString("status");
                    if ("accepted".equals(status)) {
                        String driverId = snapshot.getString("driverId");
                        tvRideStatus.setText("Status: Driver Accepted!");
                        tvDriverInfo.setVisibility(View.VISIBLE);
                        loadDriverInfo(driverId);
                        trackDriverLocation(driverId);
                    } else if ("started".equals(status)) {
                        tvRideStatus.setText("Status: Ride in Progress");
                    } else if ("completed".equals(status)) {
                        tvRideStatus.setText("Status: Ride Completed");
                        tvDriverInfo.setText("");
                        tvDriverInfo.setVisibility(View.GONE);
                        if (driverMarker != null) driverMarker.remove();
                        currentRideId = null;
                    }
                });
    }

    private void loadDriverInfo(String driverId) {
        db.collection("users").document(driverId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        String name = documentSnapshot.getString("name");
                        String vehicle = documentSnapshot.getString("vehicleNumber");
                        String phone = documentSnapshot.getString("phone");
                        Double rating = documentSnapshot.getDouble("rating");

                        String info = "Driver: " + name + "\n" +
                                "Vehicle: " + vehicle + "\n" +
                                "Phone: " + phone + "\n" +
                                "Rating: " + (rating != null ? rating : "N/A");
                        tvDriverInfo.setText(info);
                    }
                });
    }

    private void trackDriverLocation(String driverId) {
        db.collection("users").document(driverId)
                .addSnapshotListener((snapshot, e) -> {
                    if (e != null || snapshot == null || !snapshot.exists()) return;

                    Map<String, Object> location = (Map<String, Object>) snapshot.get("currentLocation");
                    if (location != null && location.containsKey("latitude") && location.containsKey("longitude")) {
                        double lat = ((Number) location.get("latitude")).doubleValue();
                        double lng = ((Number) location.get("longitude")).doubleValue();
                        LatLng driverLocation = new LatLng(lat, lng);

                        if (driverMarker == null) {
                            driverMarker = mMap.addMarker(new MarkerOptions()
                                    .position(driverLocation)
                                    .title("Driver")
                                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)));
                        } else {
                            driverMarker.setPosition(driverLocation);
                        }
                        mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(driverLocation, 15));
                    }
                });
    }

    private void checkActiveRide() {
        if (mAuth.getCurrentUser() == null) return;

        String userId = mAuth.getCurrentUser().getUid();
        db.collection("rides")
                .whereEqualTo("riderId", userId)
                .whereIn("status", java.util.Arrays.asList("pending", "accepted", "started"))
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (!queryDocumentSnapshots.isEmpty()) {
                        DocumentSnapshot doc = queryDocumentSnapshots.getDocuments().get(0);
                        currentRideId = doc.getId();
                        String status = doc.getString("status");

                        if ("accepted".equals(status) || "started".equals(status)) {
                            String driverId = doc.getString("driverId");
                            tvDriverInfo.setVisibility(View.VISIBLE);
                            loadDriverInfo(driverId);
                            trackDriverLocation(driverId);
                        }
                        listenForDriverAcceptance(currentRideId);
                    }
                });
    }

    private void showProfile() {
        Intent intent = new Intent(this, ProfileActivity.class);
        intent.putExtra("userType", "Rider");
        startActivity(intent);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_logout) {
            logout();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void logout() {
        new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout?")
                .setPositiveButton("Yes", (dialog, which) -> {
                    if (locationCallback != null && fusedLocationClient != null) {
                        fusedLocationClient.removeLocationUpdates(locationCallback);
                    }
                    mAuth.signOut();
                    Intent intent = new Intent(RiderActivity.this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("No", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (mMap != null) {
                    onMapReady(mMap);
                }
            } else {
                Toast.makeText(this, "Location permission is required", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
