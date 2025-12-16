package com.example.ride_sharing;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DriverActivity extends AppCompatActivity implements OnMapReadyCallback {
    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private RecyclerView rvRideRequests;
    private TextView tvNoRides, tvCurrentRide;
    private Switch switchAvailable;
    private Button btnProfile, btnStartRide, btnCompleteRide;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private List<RideRequest> rideRequests;
    private RideRequestAdapter adapter;
    private static final int LOCATION_PERMISSION_REQUEST = 1;
    private String currentRideId = null;
    private Marker pickupMarker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        if (mAuth.getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_driver);

        getSupportActionBar().setTitle("Driver Mode");

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        rvRideRequests = findViewById(R.id.rvRideRequests);
        tvNoRides = findViewById(R.id.tvNoRides);
        tvCurrentRide = findViewById(R.id.tvCurrentRide);
        switchAvailable = findViewById(R.id.switchAvailable);
        btnProfile = findViewById(R.id.btnProfile);
        btnStartRide = findViewById(R.id.btnStartRide);
        btnCompleteRide = findViewById(R.id.btnCompleteRide);

        rideRequests = new ArrayList<>();
        adapter = new RideRequestAdapter(rideRequests, this::acceptRide);
        rvRideRequests.setLayoutManager(new LinearLayoutManager(this));
        rvRideRequests.setAdapter(adapter);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.driverMap);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        switchAvailable.setOnCheckedChangeListener((buttonView, isChecked) -> {
            updateAvailability(isChecked);
        });

        btnProfile.setOnClickListener(v -> showProfile());
        btnStartRide.setOnClickListener(v -> startRide());
        btnCompleteRide.setOnClickListener(v -> completeRide());

        setupLocationUpdates();
        checkActiveRide();
        loadRideRequests();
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
    }

    private void setupLocationUpdates() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {
                if (locationResult != null) {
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
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        LatLng currentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLocation, 15));
                        startLocationUpdates();
                    }
                });
    }

    private void startLocationUpdates() {
        LocationRequest locationRequest = LocationRequest.create()
                .setInterval(3000)
                .setFastestInterval(2000)
                .setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY);

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, null);
    }

    private void updateLocationInFirebase(Location location) {
        String userId = mAuth.getCurrentUser().getUid();
        Map<String, Object> locationData = new HashMap<>();
        locationData.put("latitude", location.getLatitude());
        locationData.put("longitude", location.getLongitude());
        locationData.put("timestamp", System.currentTimeMillis());

        db.collection("users").document(userId)
                .update("currentLocation", locationData);
    }

    private void updateAvailability(boolean available) {
        String userId = mAuth.getCurrentUser().getUid();
        db.collection("users").document(userId)
                .update("available", available)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, available ? "You are now available" : "You are now offline", Toast.LENGTH_SHORT).show();
                });
    }

    private void loadRideRequests() {
        db.collection("rides")
                .whereEqualTo("status", "pending")
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null || snapshots == null) return;

                    rideRequests.clear();
                    if (mMap != null) {
                        mMap.clear();
                    }

                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        RideRequest ride = new RideRequest();
                        ride.setRideId(doc.getId());
                        ride.setRiderId(doc.getString("riderId"));
                        ride.setPickupLat(doc.getDouble("pickupLat"));
                        ride.setPickupLng(doc.getDouble("pickupLng"));
                        ride.setDestLat(doc.getDouble("destLat"));
                        ride.setDestLng(doc.getDouble("destLng"));
                        ride.setStatus(doc.getString("status"));
                        ride.setTimestamp(doc.getLong("timestamp"));

                        rideRequests.add(ride);

                        if (mMap != null) {
                            LatLng pickupLocation = new LatLng(ride.getPickupLat(), ride.getPickupLng());
                            mMap.addMarker(new MarkerOptions()
                                    .position(pickupLocation)
                                    .title("Pickup Location")
                                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
                        }
                    }

                    adapter.notifyDataSetChanged();
                    tvNoRides.setVisibility(rideRequests.isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
                });
    }

    private void acceptRide(RideRequest ride) {
        String driverId = mAuth.getCurrentUser().getUid();

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "accepted");
        updates.put("driverId", driverId);
        updates.put("acceptedTime", System.currentTimeMillis());

        db.collection("rides").document(ride.getRideId()).update(updates)
                .addOnSuccessListener(aVoid -> {
                    currentRideId = ride.getRideId();
                    Toast.makeText(DriverActivity.this, "Ride accepted!", Toast.LENGTH_SHORT).show();

                    loadRiderInfo(ride.getRiderId());
                    showPickupLocation(ride);

                    btnStartRide.setVisibility(android.view.View.VISIBLE);
                    btnCompleteRide.setVisibility(android.view.View.GONE);
                    rvRideRequests.setVisibility(android.view.View.GONE);
                    tvCurrentRide.setVisibility(android.view.View.VISIBLE);
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(DriverActivity.this, "Failed to accept ride", Toast.LENGTH_SHORT).show();
                });
    }

    private void loadRiderInfo(String riderId) {
        db.collection("users").document(riderId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    String name = documentSnapshot.getString("name");
                    String phone = documentSnapshot.getString("phone");

                    String info = "Current Ride\nRider: " + name + "\nPhone: " + phone;
                    tvCurrentRide.setText(info);
                });
    }

    private void showPickupLocation(RideRequest ride) {
        LatLng pickup = new LatLng(ride.getPickupLat(), ride.getPickupLng());
        LatLng destination = new LatLng(ride.getDestLat(), ride.getDestLng());

        if (mMap != null) {
            mMap.clear();
            pickupMarker = mMap.addMarker(new MarkerOptions()
                    .position(pickup)
                    .title("Pickup Location")
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));

            mMap.addMarker(new MarkerOptions()
                    .position(destination)
                    .title("Destination")
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));

            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(pickup, 14));
        }
    }

    private void startRide() {
        if (currentRideId == null) return;

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "started");
        updates.put("startTime", System.currentTimeMillis());

        db.collection("rides").document(currentRideId).update(updates)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Ride started!", Toast.LENGTH_SHORT).show();
                    btnStartRide.setVisibility(android.view.View.GONE);
                    btnCompleteRide.setVisibility(android.view.View.VISIBLE);
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to start ride", Toast.LENGTH_SHORT).show();
                });
    }

    private void completeRide() {
        if (currentRideId == null) return;

        new AlertDialog.Builder(this)
                .setTitle("Complete Ride")
                .setMessage("Are you sure you want to complete this ride?")
                .setPositiveButton("Yes", (dialog, which) -> {
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("status", "completed");
                    updates.put("endTime", System.currentTimeMillis());

                    db.collection("rides").document(currentRideId).update(updates)
                            .addOnSuccessListener(aVoid -> {
                                Toast.makeText(this, "Ride completed!", Toast.LENGTH_SHORT).show();
                                currentRideId = null;

                                btnStartRide.setVisibility(android.view.View.GONE);
                                btnCompleteRide.setVisibility(android.view.View.GONE);
                                tvCurrentRide.setVisibility(android.view.View.GONE);
                                rvRideRequests.setVisibility(android.view.View.VISIBLE);

                                if (pickupMarker != null) pickupMarker.remove();
                                mMap.clear();
                            })
                            .addOnFailureListener(e -> {
                                Toast.makeText(this, "Failed to complete ride", Toast.LENGTH_SHORT).show();
                            });
                })
                .setNegativeButton("No", null)
                .show();
    }

    private void checkActiveRide() {
        String userId = mAuth.getCurrentUser().getUid();
        db.collection("rides")
                .whereEqualTo("driverId", userId)
                .whereIn("status", java.util.Arrays.asList("accepted", "started"))
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (!queryDocumentSnapshots.isEmpty()) {
                        DocumentSnapshot doc = queryDocumentSnapshots.getDocuments().get(0);
                        currentRideId = doc.getId();
                        String status = doc.getString("status");
                        String riderId = doc.getString("riderId");

                        RideRequest ride = new RideRequest();
                        ride.setPickupLat(doc.getDouble("pickupLat"));
                        ride.setPickupLng(doc.getDouble("pickupLng"));
                        ride.setDestLat(doc.getDouble("destLat"));
                        ride.setDestLng(doc.getDouble("destLng"));

                        loadRiderInfo(riderId);
                        showPickupLocation(ride);

                        if ("accepted".equals(status)) {
                            btnStartRide.setVisibility(android.view.View.VISIBLE);
                        } else if ("started".equals(status)) {
                            btnStartRide.setVisibility(android.view.View.GONE);
                            btnCompleteRide.setVisibility(android.view.View.VISIBLE);
                        }

                        rvRideRequests.setVisibility(android.view.View.GONE);
                        tvCurrentRide.setVisibility(android.view.View.VISIBLE);
                    }
                });
    }

    private void showProfile() {
        Intent intent = new Intent(this, ProfileActivity.class);
        intent.putExtra("userType", "Driver");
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
                    updateAvailability(false);
                    fusedLocationClient.removeLocationUpdates(locationCallback);
                    mAuth.signOut();
                    Intent intent = new Intent(DriverActivity.this, LoginActivity.class);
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
                onMapReady(mMap);
            }
        }
    }
}