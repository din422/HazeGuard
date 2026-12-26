package com.example.hazeguard;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.hazeguard.model.HazeRecord;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.FirebaseFirestore;

public class DetailActivity extends AppCompatActivity {
    private TextView tvRecordId, tvLocation, tvState, tvDate, tvTime, tvApi,
            tvPm25, tvPm10, tvTemp, tvHumidity, tvStatus, tvRecommendation, tvCoords;
    private MaterialButton btnShare, btnMap, btnEdit;
    private FirebaseFirestore db;
    private String recordId;
    private HazeRecord currentRecord;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        db = FirebaseFirestore.getInstance();
        recordId = getIntent().getStringExtra("recordId");

        tvRecordId = findViewById(R.id.tvDetailRecordId);
        tvLocation = findViewById(R.id.tvDetailLocation);
        tvState = findViewById(R.id.tvDetailState);
        tvDate = findViewById(R.id.tvDetailDate);
        tvTime = findViewById(R.id.tvDetailTime);
        tvApi = findViewById(R.id.tvDetailApi);
        tvPm25 = findViewById(R.id.tvDetailPm25);
        tvPm10 = findViewById(R.id.tvDetailPm10);
        tvTemp = findViewById(R.id.tvDetailTemp);
        tvHumidity = findViewById(R.id.tvDetailHumidity);
        tvStatus = findViewById(R.id.tvDetailStatus);
        tvRecommendation = findViewById(R.id.tvDetailRecommendation);
        tvCoords = findViewById(R.id.tvDetailCoords);

        btnShare = findViewById(R.id.btnShareRecord);
        btnMap = findViewById(R.id.btnOpenMap);
        btnEdit = findViewById(R.id.btnEditRecord);

        if (recordId == null || recordId.isEmpty()) {
            Toast.makeText(this, "Record ID missing", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        btnShare.setOnClickListener(v -> shareRecord());
        btnMap.setOnClickListener(v -> openLocationInMap());
        btnEdit.setOnClickListener(v -> {
            Intent intent = new Intent(DetailActivity.this, EditRecordActivity.class);
            intent.putExtra("recordId", recordId);
            startActivity(intent);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        fetchRecordDetail();
    }

    private void fetchRecordDetail() {
        db.collection("haze_records")
                .document(recordId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        currentRecord = doc.toObject(HazeRecord.class);
                        if (currentRecord != null) {
                            if (currentRecord.getRecordId() == null || currentRecord.getRecordId().isEmpty()) {
                                currentRecord.setRecordId(doc.getId());
                            }
                            bindRecordToViews(currentRecord);
                        }
                    } else {
                        Toast.makeText(this, "Record not found", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Error loading record: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                );
    }

    private void bindRecordToViews(HazeRecord r) {
        tvRecordId.setText("Record ID: " + safeText(r.getRecordId()));
        tvLocation.setText("Location: " + safeText(r.getLocationName()));
        tvState.setText("State: " + safeText(r.getState()));
        tvDate.setText("Date: " + safeText(r.getDate()));
        tvTime.setText("Time: " + safeText(r.getTime()));
        tvApi.setText("API Reading: " + r.getApiReading());
        tvPm25.setText("PM2.5: " + (r.getPm25() != null ? r.getPm25() + " µg/m³" : "Not available"));
        tvPm10.setText("PM10: " + (r.getPm10() != null ? r.getPm10() + " µg/m³" : "Not available"));
        tvTemp.setText("Temperature: " + (r.getTemperature() != null ? r.getTemperature() + " °C" : "Not available"));
        tvHumidity.setText("Humidity: " + (r.getHumidity() != null ? r.getHumidity() + " %" : "Not available"));
        tvStatus.setText("Status: " + safeText(r.getHazeStatus()));
        tvRecommendation.setText("Recommendation: " + safeText(r.getRecommendation()));
        if (r.getLatitude() != null && r.getLongitude() != null) {
            tvCoords.setText("Coordinates: " + r.getLatitude() + ", " + r.getLongitude());
        } else {
            tvCoords.setText("Coordinates: Not available");
        }
    }

    private String safeText(String val) {
        return (val == null || val.trim().isEmpty()) ? "Not available" : val;
    }

    private void shareRecord() {
        if (currentRecord == null) return;
        String message = "HazeGuard Alert!\n"
                + "Location: " + safeText(currentRecord.getLocationName()) + ", " + safeText(currentRecord.getState()) + "\n"
                + "Date & Time: " + safeText(currentRecord.getDate()) + " " + safeText(currentRecord.getTime()) + "\n"
                + "API Reading: " + currentRecord.getApiReading() + " (" + safeText(currentRecord.getHazeStatus()) + ")\n"
                + "Advice: " + safeText(currentRecord.getRecommendation());
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, message);
        startActivity(Intent.createChooser(shareIntent, "Share via"));
    }

    private void openLocationInMap() {
        if (currentRecord == null) return;
        String query;
        if (currentRecord.getLatitude() != null && currentRecord.getLongitude() != null) {
            query = currentRecord.getLatitude() + "," + currentRecord.getLongitude()
                    + "(" + safeText(currentRecord.getLocationName()) + ")";
        } else {
            query = safeText(currentRecord.getLocationName()) + ", " + safeText(currentRecord.getState());
        }
        Uri geoUri = Uri.parse("geo:0,0?q=" + Uri.encode(query));
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, geoUri);
        startActivity(Intent.createChooser(mapIntent, "Open map with"));
    }
}