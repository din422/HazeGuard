package com.example.hazeguard;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.hazeguard.model.HazeRecord;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.IOException;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class AddHazeRecordActivity extends AppCompatActivity {

    private TextInputEditText etLocationName;
    private AutoCompleteTextView actvState;
    private TextView tvGpsCoords;
    private MaterialButton btnUseGps;
    private MaterialButton btnPickDate;
    private MaterialButton btnPickTime;
    private TextInputEditText etApiReading;
    private TextInputEditText etPm25;
    private TextInputEditText etPm10;
    private TextInputEditText etTemperature;
    private TextInputEditText etHumidity;
    private MaterialCardView cardLiveClassification;
    private ImageView ivLiveStatusIcon;
    private TextView tvLiveStatus;
    private TextView tvLiveAdvisory;
    private MaterialButton btnSaveRecord;

    private FusedLocationProviderClient fusedLocationClient;
    private final Calendar selectedCalendar = Calendar.getInstance();
    private String selectedDate;
    private String selectedTime;
    private Double currentLat = null;
    private Double currentLng = null;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fineGranted = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarseGranted = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if (Boolean.TRUE.equals(fineGranted) || Boolean.TRUE.equals(coarseGranted)) {
                    fetchCurrentLocation();
                } else {
                    Toast.makeText(this, "Location permission denied.", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_add_haze_record);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        etLocationName = findViewById(R.id.etLocationName);
        actvState = findViewById(R.id.actvState);
        tvGpsCoords = findViewById(R.id.tvGpsCoords);
        btnUseGps = findViewById(R.id.btnUseGps);
        btnPickDate = findViewById(R.id.btnPickDate);
        btnPickTime = findViewById(R.id.btnPickTime);
        etApiReading = findViewById(R.id.etApiReading);
        etPm25 = findViewById(R.id.etPm25);
        etPm10 = findViewById(R.id.etPm10);
        etTemperature = findViewById(R.id.etTemperature);
        etHumidity = findViewById(R.id.etHumidity);
        cardLiveClassification = findViewById(R.id.cardLiveClassification);
        ivLiveStatusIcon = findViewById(R.id.ivLiveStatusIcon);
        tvLiveStatus = findViewById(R.id.tvLiveStatus);
        tvLiveAdvisory = findViewById(R.id.tvLiveAdvisory);
        btnSaveRecord = findViewById(R.id.btnSaveRecord);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        // Back arrow in TopAppBar
        MaterialToolbar topAppBar = findViewById(R.id.topAppBar);
        topAppBar.setNavigationOnClickListener(v -> finish());

        // Populate State / Federal Territory dropdown
        String[] states = {
                "Johor", "Kedah", "Kelantan", "Melaka", "Negeri Sembilan",
                "Pahang", "Perak", "Perlis", "Pulau Pinang", "Sabah",
                "Sarawak", "Selangor", "Terengganu",
                "W.P. Kuala Lumpur", "W.P. Labuan", "W.P. Putrajaya"
        };
        ArrayAdapter<String> stateAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, states
        );
        actvState.setAdapter(stateAdapter);

        // GPS button
        btnUseGps.setOnClickListener(v -> requestLocationOrFetch());

        // Date & Time pickers
        updateDateTimeLabels();
        btnPickDate.setOnClickListener(v -> showDatePicker());
        btnPickTime.setOnClickListener(v -> showTimePicker());

        // Live auto-classification while typing API reading
        etApiReading.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateLiveClassification(s.toString().trim());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // Initialize classification card from default value
        if (etApiReading.getText() != null) {
            updateLiveClassification(etApiReading.getText().toString().trim());
        }

        // Save button with validation & Firestore persistence
        btnSaveRecord.setOnClickListener(v -> {
            if (!validateInputs()) {
                return;
            }
            saveRecordToFirestore();
        });
    }

    private void saveRecordToFirestore() {
        btnSaveRecord.setEnabled(false);
        btnSaveRecord.setText("Saving...");

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference docRef = db.collection("haze_records").document();

        HazeRecord record = new HazeRecord();
        record.setRecordId(docRef.getId());
        record.setLocationName(getTrimmedText(etLocationName));
        record.setState(actvState.getText() != null ? actvState.getText().toString().trim() : "");
        record.setDate(selectedDate);
        record.setTime(selectedTime);
        record.setApiReading(Integer.parseInt(getTrimmedText(etApiReading)));
        record.setPm25(parseOptionalDouble(etPm25));
        record.setPm10(parseOptionalDouble(etPm10));
        record.setTemperature(parseOptionalDouble(etTemperature));
        record.setHumidity(parseOptionalDouble(etHumidity));
        record.setLatitude(currentLat);
        record.setLongitude(currentLng);
        record.setHazeStatus(tvLiveStatus.getText().toString());
        record.setRecommendation(tvLiveAdvisory.getText().toString());
        String uid = FirebaseAuth.getInstance().getUid();
        record.setUserId(uid != null ? uid : "");

        docRef.set(record)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Haze record saved!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    btnSaveRecord.setEnabled(true);
                    btnSaveRecord.setText("SAVE RECORD");
                    Toast.makeText(this, "Failed to save: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private String getTrimmedText(TextInputEditText field) {
        return field.getText() != null ? field.getText().toString().trim() : "";
    }

    private Double parseOptionalDouble(TextInputEditText field) {
        String text = getTrimmedText(field);
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void requestLocationOrFetch() {
        boolean fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;

        if (fine || coarse) {
            fetchCurrentLocation();
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    @SuppressLint("MissingPermission")
    private void fetchCurrentLocation() {
        btnUseGps.setEnabled(false);
        btnUseGps.setText("Getting Location...");

        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        applyLocation(location);
                    } else {
                        fusedLocationClient.getLastLocation().addOnSuccessListener(this, lastLoc -> {
                            if (lastLoc != null) {
                                applyLocation(lastLoc);
                            } else {
                                resetGpsButton();
                                Toast.makeText(this, "Unable to get GPS location. Make sure Location is enabled.", Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                })
                .addOnFailureListener(this, e -> {
                    resetGpsButton();
                    Toast.makeText(this, "Location error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void applyLocation(Location location) {
        currentLat = location.getLatitude();
        currentLng = location.getLongitude();
        tvGpsCoords.setText(String.format(Locale.US, "GPS: %.4f, %.4f", currentLat, currentLng));

        // Reverse-geocode city & state in background
        new Thread(() -> {
            String city = null;
            String state = null;
            try {
                Geocoder geocoder = new Geocoder(this, Locale.getDefault());
                List<Address> addresses = geocoder.getFromLocation(currentLat, currentLng, 1);
                if (addresses != null && !addresses.isEmpty()) {
                    Address addr = addresses.get(0);
                    city = addr.getLocality();
                    if (city == null || city.isEmpty()) {
                        city = addr.getSubAdminArea();
                    }
                    state = addr.getAdminArea();
                }
            } catch (IOException ignored) {
            }

            String finalCity = city;
            String finalState = state;
            runOnUiThread(() -> {
                if (finalCity != null && !finalCity.isEmpty()) {
                    etLocationName.setText(finalCity);
                }
                if (finalState != null && !finalState.isEmpty()) {
                    actvState.setText(finalState, false);
                }
                resetGpsButton();
                Toast.makeText(this, "Location updated!", Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    private void resetGpsButton() {
        btnUseGps.setEnabled(true);
        btnUseGps.setText("Use My Location (GPS)");
    }

    private void showDatePicker() {
        int year = selectedCalendar.get(Calendar.YEAR);
        int month = selectedCalendar.get(Calendar.MONTH);
        int day = selectedCalendar.get(Calendar.DAY_OF_MONTH);

        new DatePickerDialog(this, (view, y, m, d) -> {
            selectedCalendar.set(Calendar.YEAR, y);
            selectedCalendar.set(Calendar.MONTH, m);
            selectedCalendar.set(Calendar.DAY_OF_MONTH, d);
            updateDateTimeLabels();
        }, year, month, day).show();
    }

    private void showTimePicker() {
        int hour = selectedCalendar.get(Calendar.HOUR_OF_DAY);
        int minute = selectedCalendar.get(Calendar.MINUTE);

        new TimePickerDialog(this, (view, h, min) -> {
            selectedCalendar.set(Calendar.HOUR_OF_DAY, h);
            selectedCalendar.set(Calendar.MINUTE, min);
            updateDateTimeLabels();
        }, hour, minute, true).show();
    }

    private void updateDateTimeLabels() {
        selectedDate = String.format(
                Locale.US, "%04d-%02d-%02d",
                selectedCalendar.get(Calendar.YEAR),
                selectedCalendar.get(Calendar.MONTH) + 1,
                selectedCalendar.get(Calendar.DAY_OF_MONTH)
        );
        selectedTime = String.format(
                Locale.US, "%02d:%02d",
                selectedCalendar.get(Calendar.HOUR_OF_DAY),
                selectedCalendar.get(Calendar.MINUTE)
        );
        btnPickDate.setText("Date *\n" + selectedDate);
        btnPickTime.setText("Time *\n" + selectedTime);
    }

    private void updateLiveClassification(String rawValue) {
        if (rawValue.isEmpty()) {
            setClassificationCard(
                    R.color.light_surface_container_low,
                    R.drawable.warning,
                    "Enter API",
                    "Enter an API reading between 0 and 500."
            );
            return;
        }

        int api;
        try {
            api = Integer.parseInt(rawValue);
        } catch (NumberFormatException e) {
            setClassificationCard(
                    R.color.light_surface_container_low,
                    R.drawable.warning,
                    "Invalid API",
                    "Please enter a whole number between 0 and 500."
            );
            return;
        }

        if (api < 0 || api > 500) {
            setClassificationCard(
                    R.color.light_surface_container_low,
                    R.drawable.warning,
                    "Out of Range",
                    "API reading must be between 0 and 500."
            );
        } else if (api <= 50) {
            setClassificationCard(
                    R.color.light_haze_good,
                    R.drawable.good,
                    "Good",
                    "Normal outdoor activities. Air quality is clean and safe."
            );
        } else if (api <= 100) {
            setClassificationCard(
                    R.color.light_haze_moderate,
                    R.drawable.moderate,
                    "Moderate",
                    "Reduce prolonged or strenuous outdoor activities if sensitive."
            );
        } else if (api <= 200) {
            setClassificationCard(
                    R.color.light_haze_unhealthy,
                    R.drawable.warning,
                    "Unhealthy",
                    "Reduce outdoor activities, especially for sensitive groups."
            );
        } else if (api <= 300) {
            setClassificationCard(
                    R.color.light_haze_very_unhealthy,
                    R.drawable.varning,
                    "Very Unhealthy",
                    "Avoid strenuous outdoor activities. Wear an N95 mask."
            );
        } else {
            setClassificationCard(
                    R.color.light_haze_hazardous,
                    R.drawable.hazard,
                    "Hazardous",
                    "Minimise outdoor exposure and follow official health advisories."
            );
        }
    }

    private void setClassificationCard(int bgColorRes, int iconRes, String status, String advisory) {
        cardLiveClassification.setCardBackgroundColor(ContextCompat.getColor(this, bgColorRes));
        ivLiveStatusIcon.setImageResource(iconRes);
        tvLiveStatus.setText(status);
        tvLiveAdvisory.setText(advisory);
    }

    private boolean validateInputs() {
        String location = getTrimmedText(etLocationName);
        if (location.isEmpty()) {
            etLocationName.setError("Location name is required");
            etLocationName.requestFocus();
            return false;
        }

        String state = actvState.getText() != null ? actvState.getText().toString().trim() : "";
        if (state.isEmpty()) {
            actvState.setError("Please select a state");
            actvState.requestFocus();
            return false;
        }

        String apiText = getTrimmedText(etApiReading);
        if (apiText.isEmpty()) {
            etApiReading.setError("API reading is required");
            etApiReading.requestFocus();
            return false;
        }

        int api;
        try {
            api = Integer.parseInt(apiText);
        } catch (NumberFormatException e) {
            etApiReading.setError("Enter a valid number");
            etApiReading.requestFocus();
            return false;
        }

        if (api < 0 || api > 500) {
            etApiReading.setError("API must be between 0 and 500");
            etApiReading.requestFocus();
            return false;
        }

        String humidityText = getTrimmedText(etHumidity);
        if (!humidityText.isEmpty()) {
            try {
                double humidity = Double.parseDouble(humidityText);
                if (humidity < 0 || humidity > 100) {
                    etHumidity.setError("Humidity must be 0 - 100%");
                    etHumidity.requestFocus();
                    return false;
                }
            } catch (NumberFormatException e) {
                etHumidity.setError("Enter a valid number");
                etHumidity.requestFocus();
                return false;
            }
        }

        return true;
    }
}
