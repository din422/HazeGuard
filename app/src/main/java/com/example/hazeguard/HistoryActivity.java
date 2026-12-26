package com.example.hazeguard;

import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.hazeguard.adapter.HazeAdapter;
import com.example.hazeguard.model.HazeRecord;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import java.util.ArrayList;
import java.util.List;

public class HistoryActivity extends AppCompatActivity implements SensorEventListener {
    private RecyclerView recyclerView;
    private SearchView searchView;
    private HazeAdapter adapter;
    private FirebaseFirestore db;
    private SensorManager sensorManager;
    private Sensor accelerometer;
    private long lastShakeTime = 0;
    // 1.8g lebih mudah dicetuskan daripada 2.5g, tetapi masih perlukan sentakan.
    private static final float SHAKE_THRESHOLD = 1.8f;
    private static final long SHAKE_COOLDOWN_MS = 1500L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        db = FirebaseFirestore.getInstance();
        recyclerView = findViewById(R.id.recyclerViewHistory);
        searchView = findViewById(R.id.searchViewHistory);

        adapter = new HazeAdapter(record -> {
            if (record != null && record.getRecordId() != null && !record.getRecordId().isEmpty()) {
                Intent intent = new Intent(HistoryActivity.this, DetailActivity.class);
                intent.putExtra("recordId", record.getRecordId());
                startActivity(intent);
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                adapter.filter(query);
                return true;
            }
            @Override
            public boolean onQueryTextChange(String newText) {
                adapter.filter(newText);
                return true;
            }
        });

        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        if (accelerometer == null) {
            Toast.makeText(this, "Accelerometer not available on this device", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadRecords();
        if (sensorManager != null && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    private void loadRecords() {
        db.collection("haze_records")
                .orderBy("date", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<HazeRecord> list = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        HazeRecord r = doc.toObject(HazeRecord.class);
                        if (r != null) {
                            if (r.getRecordId() == null || r.getRecordId().isEmpty()) {
                                r.setRecordId(doc.getId());
                            }
                            list.add(r);
                        }
                    }
                    adapter.setData(list);
                    String currentQuery = searchView.getQuery().toString();
                    if (!currentQuery.isEmpty()) {
                        adapter.filter(currentQuery);
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to load records: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                );
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event == null || event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) {
            return;
        }
        float x = event.values[0];
        float y = event.values[1];
        float z = event.values[2];
        double gForce = Math.sqrt((x * x) + (y * y) + (z * z)) / SensorManager.GRAVITY_EARTH;
        long now = System.currentTimeMillis();
        if (gForce > SHAKE_THRESHOLD && (now - lastShakeTime) > SHAKE_COOLDOWN_MS) {
            lastShakeTime = now;
            Toast.makeText(this, "Refreshing records...", Toast.LENGTH_SHORT).show();
            loadRecords();
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Not required
    }
}