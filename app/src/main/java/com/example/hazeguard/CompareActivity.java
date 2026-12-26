package com.example.hazeguard;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.hazeguard.model.HazeRecord;
import com.example.hazeguard.utils.HazeUtils;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public class CompareActivity extends AppCompatActivity implements SensorEventListener {

    private static final float SHAKE_THRESHOLD = 1.8f;   // dalam unit graviti (g)
    private static final long SHAKE_COOLDOWN_MS = 1500;  // elak refresh berulang

    private Spinner spLocationA, spLocationB;
    private BarChart barChart;
    private TextView tvResult, tvShakeHint;

    // Rekod dikumpul ikut nama lokasi (TreeMap = tersusun ikut abjad)
    private final Map<String, List<HazeRecord>> byLocation = new TreeMap<>();

    private SensorManager sensorManager;
    private Sensor accelerometer;
    private long lastShakeTime = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_compare);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        spLocationA = findViewById(R.id.spLocationA);
        spLocationB = findViewById(R.id.spLocationB);
        barChart = findViewById(R.id.barChart);
        tvResult = findViewById(R.id.tvResult);
        tvShakeHint = findViewById(R.id.tvShakeHint);
        MaterialButton btnCompare = findViewById(R.id.btnCompare);

        btnCompare.setOnClickListener(v -> compare());

        // Sensor accelerometer: goncang telefon untuk muat semula data
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accelerometer == null) {
            tvShakeHint.setText("Accelerometer not available on this device");
        }

        setupChart();
        loadRecords();
    }

    /* ---------------- Data dari Firestore ---------------- */

    private void loadRecords() {
        FirebaseFirestore.getInstance()
                .collection("haze_records")
                .get()
                .addOnSuccessListener(snapshot -> {
                    // Ingat pilihan semasa supaya tidak hilang selepas refresh
                    String prevA = spLocationA.getSelectedItem() != null
                            ? spLocationA.getSelectedItem().toString() : null;
                    String prevB = spLocationB.getSelectedItem() != null
                            ? spLocationB.getSelectedItem().toString() : null;

                    byLocation.clear();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        HazeRecord r = doc.toObject(HazeRecord.class);
                        if (r == null || r.getLocationName() == null) continue;
                        String key = r.getLocationName().trim();
                        if (key.isEmpty()) continue;
                        if (!byLocation.containsKey(key)) {
                            byLocation.put(key, new ArrayList<>());
                        }
                        byLocation.get(key).add(r);
                    }

                    List<String> names = new ArrayList<>(byLocation.keySet());
                    ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                            android.R.layout.simple_spinner_dropdown_item, names);
                    spLocationA.setAdapter(adapter);
                    spLocationB.setAdapter(adapter);

                    if (names.size() >= 2) {
                        // Pulihkan pilihan lama jika lokasi itu masih wujud
                        int idxA = (prevA != null) ? names.indexOf(prevA) : -1;
                        int idxB = (prevB != null) ? names.indexOf(prevB) : -1;
                        spLocationA.setSelection(idxA >= 0 ? idxA : 0);
                        spLocationB.setSelection(idxB >= 0 ? idxB : 1);
                        compare();
                    } else {
                        barChart.clear();
                        tvResult.setText("Add records for at least 2 different locations to compare.");
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to load data: " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
    }

    /* ---------------- Banding dua lokasi ---------------- */

    private void compare() {
        if (spLocationA.getSelectedItem() == null || spLocationB.getSelectedItem() == null) {
            Toast.makeText(this, "No locations to compare yet", Toast.LENGTH_SHORT).show();
            return;
        }
        String a = spLocationA.getSelectedItem().toString();
        String b = spLocationB.getSelectedItem().toString();
        if (a.equals(b)) {
            Toast.makeText(this, "Please choose two different locations", Toast.LENGTH_SHORT).show();
            return;
        }

        List<HazeRecord> listA = byLocation.get(a);
        List<HazeRecord> listB = byLocation.get(b);
        if (listA == null || listB == null) return;

        double avgA = average(listA), avgB = average(listB);
        int maxA = highest(listA), maxB = highest(listB);
        int roundA = (int) Math.round(avgA), roundB = (int) Math.round(avgB);

        // Carta bar purata API
        List<BarEntry> entries = new ArrayList<>();
        entries.add(new BarEntry(0f, (float) avgA));
        entries.add(new BarEntry(1f, (float) avgB));

        BarDataSet set = new BarDataSet(entries, "Average API");
        set.setColors(HazeUtils.getColor(roundA), HazeUtils.getColor(roundB));
        set.setValueTextSize(12f);
        set.setValueTextColor(ContextCompat.getColor(this, R.color.light_on_surface));

        BarData data = new BarData(set);
        data.setBarWidth(0.5f);
        barChart.setData(data);
        barChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(new String[]{a, b}));
        barChart.animateY(600);
        barChart.invalidate();

        // Ringkasan teks
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "%s: average API %d (%s), highest %d, %d reading(s)\n",
                a, roundA, HazeUtils.getStatus(roundA), maxA, listA.size()));
        sb.append(String.format(Locale.US, "%s: average API %d (%s), highest %d, %d reading(s)\n\n",
                b, roundB, HazeUtils.getStatus(roundB), maxB, listB.size()));
        if (roundA == roundB) {
            sb.append("Both locations have the same average air quality.");
        } else {
            String worse = roundA > roundB ? a : b;
            sb.append(String.format(Locale.US,
                    "%s has worse air quality by %d API points.", worse, Math.abs(roundA - roundB)));
        }
        tvResult.setText(sb.toString());
    }

    private double average(List<HazeRecord> list) {
        if (list == null || list.isEmpty()) return 0;
        double sum = 0;
        for (HazeRecord r : list) sum += r.getApiReading();
        return sum / list.size();
    }

    private int highest(List<HazeRecord> list) {
        int max = 0;
        if (list == null) return max;
        for (HazeRecord r : list) max = Math.max(max, r.getApiReading());
        return max;
    }

    private void setupChart() {
        int textColor = ContextCompat.getColor(this, R.color.light_on_surface);
        barChart.getDescription().setEnabled(false);
        barChart.getLegend().setEnabled(false);
        barChart.setNoDataText("Choose two locations and tap COMPARE");
        barChart.setNoDataTextColor(textColor);
        barChart.getAxisRight().setEnabled(false);
        barChart.getAxisLeft().setAxisMinimum(0f);
        barChart.getAxisLeft().setTextColor(textColor);

        XAxis xAxis = barChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGranularity(1f);
        xAxis.setDrawGridLines(false);
        xAxis.setTextColor(textColor);
    }

    /* ---------------- Sensor accelerometer ---------------- */

    @Override
    protected void onResume() {
        super.onResume();
        if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) return;
        float x = event.values[0], y = event.values[1], z = event.values[2];
        double gForce = Math.sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH;
        long now = System.currentTimeMillis();
        if (gForce > SHAKE_THRESHOLD && now - lastShakeTime > SHAKE_COOLDOWN_MS) {
            lastShakeTime = now;
            Toast.makeText(this, "Refreshing data...", Toast.LENGTH_SHORT).show();
            loadRecords();
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) { }
}
