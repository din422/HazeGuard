package com.example.hazeguard;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.hazeguard.model.HazeRecord;
import com.example.hazeguard.utils.HazeUtils;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public class EditRecordActivity extends AppCompatActivity {
    private EditText etLocation, etDate, etTime, etApi, etPm25, etPm10, etTemp, etHumidity;
    private AutoCompleteTextView actvState;
    private MaterialButton btnUpdate, btnDelete;
    private FirebaseFirestore db;
    private String recordId;

    private static final String[] MALAYSIA_STATES = {
            "Johor", "Kedah", "Kelantan", "Melaka", "Negeri Sembilan",
            "Pahang", "Perak", "Perlis", "Pulau Pinang", "Sabah",
            "Sarawak", "Selangor", "Terengganu",
            "W.P. Kuala Lumpur", "W.P. Labuan", "W.P. Putrajaya"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_record);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        db = FirebaseFirestore.getInstance();
        recordId = getIntent().getStringExtra("recordId");

        etLocation = findViewById(R.id.etEditLocation);
        actvState = findViewById(R.id.actvEditState);
        etDate = findViewById(R.id.etEditDate);
        etTime = findViewById(R.id.etEditTime);
        etApi = findViewById(R.id.etEditApi);
        etPm25 = findViewById(R.id.etEditPm25);
        etPm10 = findViewById(R.id.etEditPm10);
        etTemp = findViewById(R.id.etEditTemp);
        etHumidity = findViewById(R.id.etEditHumidity);
        btnUpdate = findViewById(R.id.btnUpdateRecord);
        btnDelete = findViewById(R.id.btnDeleteRecord);

        ArrayAdapter<String> stateAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, MALAYSIA_STATES);
        actvState.setAdapter(stateAdapter);
        actvState.setOnClickListener(v -> actvState.showDropDown());

        if (recordId == null || recordId.isEmpty()) {
            Toast.makeText(this, "Invalid record ID", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        loadExistingRecord();
        btnUpdate.setOnClickListener(v -> updateRecord());
        btnDelete.setOnClickListener(v -> confirmDeleteRecord());
    }

    private void loadExistingRecord() {
        db.collection("haze_records")
                .document(recordId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        HazeRecord r = doc.toObject(HazeRecord.class);
                        if (r != null) {
                            etLocation.setText(r.getLocationName());
                            actvState.setText(r.getState(), false);
                            etDate.setText(r.getDate());
                            etTime.setText(r.getTime());
                            etApi.setText(String.valueOf(r.getApiReading()));
                            if (r.getPm25() != null) etPm25.setText(String.valueOf(r.getPm25()));
                            if (r.getPm10() != null) etPm10.setText(String.valueOf(r.getPm10()));
                            if (r.getTemperature() != null) etTemp.setText(String.valueOf(r.getTemperature()));
                            if (r.getHumidity() != null) etHumidity.setText(String.valueOf(r.getHumidity()));
                        }
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to load record: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                );
    }

    private boolean validateInput() {
        String loc = etLocation.getText().toString().trim();
        if (loc.isEmpty()) {
            etLocation.setError("Location is required");
            return false;
        }
        String state = actvState.getText() != null ? actvState.getText().toString().trim() : "";
        if (state.isEmpty()) {
            actvState.setError("Please select a state");
            return false;
        }
        if (etDate.getText().toString().trim().isEmpty() || etTime.getText().toString().trim().isEmpty()) {
            Toast.makeText(this, "Date and time are required", Toast.LENGTH_SHORT).show();
            return false;
        }
        String apiStr = etApi.getText().toString().trim();
        if (apiStr.isEmpty()) {
            etApi.setError("API is required");
            return false;
        }
        int api;
        try {
            api = Integer.parseInt(apiStr);
        } catch (NumberFormatException e) {
            etApi.setError("Invalid API number");
            return false;
        }
        if (api < 0 || api > 500) {
            etApi.setError("API must be between 0 and 500");
            return false;
        }
        Double humidity = parseOptionalDouble(etHumidity);
        if (humidity != null && (humidity < 0 || humidity > 100)) {
            etHumidity.setError("Humidity must be 0-100%");
            return false;
        }
        return true;
    }

    private Double parseOptionalDouble(EditText et) {
        String s = et.getText().toString().trim();
        if (s.isEmpty()) return null;
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            et.setError("Invalid decimal value");
            return null;
        }
    }

    private void updateRecord() {
        if (!validateInput()) return;
        int api = Integer.parseInt(etApi.getText().toString().trim());
        String newStatus = HazeUtils.getStatus(api);
        String newRecommendation = HazeUtils.getRecommendation(api);

        Map<String, Object> updates = new HashMap<>();
        updates.put("locationName", etLocation.getText().toString().trim());
        updates.put("state", actvState.getText().toString().trim());
        updates.put("date", etDate.getText().toString().trim());
        updates.put("time", etTime.getText().toString().trim());
        updates.put("apiReading", api);
        updates.put("pm25", parseOptionalDouble(etPm25));
        updates.put("pm10", parseOptionalDouble(etPm10));
        updates.put("temperature", parseOptionalDouble(etTemp));
        updates.put("humidity", parseOptionalDouble(etHumidity));
        updates.put("hazeStatus", newStatus);
        updates.put("recommendation", newRecommendation);

        db.collection("haze_records")
                .document(recordId)
                .update(updates)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Record updated", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Update failed: " + e.getMessage(), Toast.LENGTH_LONG).show()
                );
    }

    private void confirmDeleteRecord() {
        new AlertDialog.Builder(this)
                .setTitle("Delete record")
                .setMessage("Are you sure? This cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> deleteRecord())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteRecord() {
        btnDelete.setEnabled(false);
        db.collection("haze_records")
                .document(recordId)
                .delete()
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Record deleted", Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                })
                .addOnFailureListener(e -> {
                    btnDelete.setEnabled(true);
                    android.util.Log.e("EditRecordActivity", "Delete failed for " + recordId, e);
                    Toast.makeText(this, "Delete failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }
}