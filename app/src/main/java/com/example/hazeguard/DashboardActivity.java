package com.example.hazeguard;

import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;

import com.example.hazeguard.model.HazeRecord;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Locale;

public class DashboardActivity extends AppCompatActivity implements SensorEventListener {

    private static final float DARK_LUX_THRESHOLD = 20f;
    private static final float LIGHT_LUX_THRESHOLD = 40f;
    private static HazeRecord cachedLatestRecord = null;

    private ImageView ivAmbientIcon;
    private TextView tvAmbientLight;
    private MaterialCardView cardHeroStatus;
    private TextView tvApiValue;
    private TextView tvApiBadge;
    private TextView tvLocation;
    private TextView tvTimestamp;
    private TextView tvAdvisory;

    private SensorManager sensorManager;
    private Sensor lightSensor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        TextView tvGreeting = findViewById(R.id.tvGreeting);
        Button btnLogout = findViewById(R.id.btnLogout);
        ivAmbientIcon = findViewById(R.id.ivAmbientIcon);
        tvAmbientLight = findViewById(R.id.tvAmbientLight);
        cardHeroStatus = findViewById(R.id.cardHeroStatus);
        tvApiValue = findViewById(R.id.tvApiValue);
        tvApiBadge = findViewById(R.id.tvApiBadge);
        tvLocation = findViewById(R.id.tvLocation);
        tvTimestamp = findViewById(R.id.tvTimestamp);
        tvAdvisory = findViewById(R.id.tvAdvisory);

        if (cachedLatestRecord != null) {
            displayLatestRecord(cachedLatestRecord);
        } else {
            cardHeroStatus.setCardBackgroundColor(ContextCompat.getColor(this, R.color.light_surface_container_low));
            tvApiValue.setText("--");
            tvApiBadge.setText("Loading...");
            tvLocation.setText("Fetching latest reading...");
            tvTimestamp.setText("");
            tvAdvisory.setText("Loading latest air quality data...");
        }

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            String name = user.getDisplayName();
            if (name == null || name.trim().isEmpty()) {
                String email = user.getEmail();
                if (email != null && email.contains("@")) {
                    name = email.substring(0, email.indexOf("@"));
                } else {
                    name = "User";
                }
            }
            tvGreeting.setText("Hi, " + name);
        }

        if (AppCompatDelegate.getDefaultNightMode() == AppCompatDelegate.MODE_NIGHT_YES) {
            ivAmbientIcon.setImageResource(R.drawable.moon);
        }
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT);
        }
        if (lightSensor == null) {
            tvAmbientLight.setText("Ambient light: N/A");
        }

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(DashboardActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        MaterialCardView cardAddRecord = findViewById(R.id.cardAddRecord);
        cardAddRecord.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, AddHazeRecordActivity.class))
        );

        MaterialCardView cardHealthTips = findViewById(R.id.cardHealthTips);
        cardHealthTips.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, ApiGuideActivity.class))
        );

        MaterialCardView cardHistory = findViewById(R.id.cardHistory);
        cardHistory.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, HistoryActivity.class))
        );

        MaterialCardView cardReport = findViewById(R.id.cardReport);
        cardReport.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, ReportActivity.class))
        );

        MaterialCardView cardCompare = findViewById(R.id.cardCompare);
        cardCompare.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, CompareActivity.class))
        );

        MaterialCardView cardProfile = findViewById(R.id.cardProfile);
        cardProfile.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, ProfileActivity.class))
        );

        MaterialButton btnViewDetails = findViewById(R.id.btnViewDetails);
        btnViewDetails.setOnClickListener(v -> {
            if (cachedLatestRecord == null || cachedLatestRecord.getRecordId() == null) {
                Toast.makeText(this, "No reading yet", Toast.LENGTH_SHORT).show();
                return;
            }
            // Explicit intent: buka butiran bacaan terkini
            Intent detailIntent = new Intent(DashboardActivity.this, DetailActivity.class);
            detailIntent.putExtra("recordId", cachedLatestRecord.getRecordId());
            startActivity(detailIntent);
        });

        BottomNavigationView bottomNav = findViewById(R.id.bottomNavigation);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                return true;
            } else if (id == R.id.nav_history) {
                startActivity(new Intent(DashboardActivity.this, HistoryActivity.class));
                return true;
            } else if (id == R.id.nav_reports) {
                startActivity(new Intent(DashboardActivity.this, ReportActivity.class));
                bottomNav.setSelectedItemId(R.id.nav_home);
                return true;
            } else if (id == R.id.nav_profile) {
                startActivity(new Intent(DashboardActivity.this, ProfileActivity.class));
                bottomNav.setSelectedItemId(R.id.nav_home);
                return true;
            }
            return false;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorManager != null && lightSensor != null) {
            sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
        loadLatestReading();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    private void loadLatestReading() {
        FirebaseFirestore.getInstance()
                .collection("haze_records")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    HazeRecord latest = null;
                    String latestDateTime = "";

                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        HazeRecord record = doc.toObject(HazeRecord.class);
                        if (record == null) continue;

                        String date = record.getDate() != null ? record.getDate() : "";
                        String time = record.getTime() != null ? record.getTime() : "";
                        String dateTime = date + " " + time;

                        if (latest == null || dateTime.compareTo(latestDateTime) >= 0) {
                            latest = record;
                            latestDateTime = dateTime;
                        }
                    }

                    if (latest != null) {
                        cachedLatestRecord = latest;
                        displayLatestRecord(latest);
                    }
                });
    }

    private void displayLatestRecord(HazeRecord record) {
        int api = record.getApiReading();
        tvApiValue.setText(String.valueOf(api));
        tvApiBadge.setText(record.getHazeStatus() != null ? record.getHazeStatus() : getStatusLabel(api));

        String loc = record.getLocationName() != null ? record.getLocationName() : "";
        String state = record.getState() != null ? record.getState() : "";
        if (!loc.isEmpty() && !state.isEmpty()) {
            tvLocation.setText(loc + ", " + state);
        } else {
            tvLocation.setText(!loc.isEmpty() ? loc : state);
        }

        String date = record.getDate() != null ? record.getDate() : "";
        String time = record.getTime() != null ? record.getTime() : "";
        tvTimestamp.setText((date + " " + time).trim());

        if (record.getRecommendation() != null && !record.getRecommendation().isEmpty()) {
            tvAdvisory.setText(record.getRecommendation());
        }

        cardHeroStatus.setCardBackgroundColor(ContextCompat.getColor(this, getStatusColorRes(api)));
    }

    private String getStatusLabel(int api) {
        if (api <= 50) return "Good";
        if (api <= 100) return "Moderate";
        if (api <= 200) return "Unhealthy";
        if (api <= 300) return "Very Unhealthy";
        return "Hazardous";
    }

    private int getStatusColorRes(int api) {
        if (api <= 50) return R.color.light_haze_good;
        if (api <= 100) return R.color.light_haze_moderate;
        if (api <= 200) return R.color.light_haze_unhealthy;
        if (api <= 300) return R.color.light_haze_very_unhealthy;
        return R.color.light_haze_hazardous;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_LIGHT) return;

        float lux = event.values[0];
        tvAmbientLight.setText(String.format(Locale.US, "Ambient light: %.0f lx", lux));

        int currentMode = AppCompatDelegate.getDefaultNightMode();
        if (lux < DARK_LUX_THRESHOLD) {
            ivAmbientIcon.setImageResource(R.drawable.moon);
            if (currentMode != AppCompatDelegate.MODE_NIGHT_YES) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            }
        } else if (lux >= LIGHT_LUX_THRESHOLD) {
            ivAmbientIcon.setImageResource(R.drawable.sun);
            if (currentMode != AppCompatDelegate.MODE_NIGHT_NO) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Not needed
    }
}