package com.example.hazeguard;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.hazeguard.model.HazeRecord;
import com.example.hazeguard.utils.HazeUtils;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.LimitLine;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.color.MaterialColors;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ReportActivity extends AppCompatActivity {

    private static final int MODE_LOCATION = 0;
    private static final int MODE_TIME = 1;

    private static final String[] DATE_PATTERNS = {
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd h:mm a",
            "dd/MM/yyyy HH:mm",
            "dd/MM/yyyy h:mm a"
    };

    private BarChart barChart;
    private LineChart lineChart;
    private TextView tvChartTitle, tvEmpty, tvReportRange, tvTrend;
    private TextView tvStatCount, tvStatLocations, tvStatAvg, tvStatMax;

    private final List<HazeRecord> records = new ArrayList<>();
    private int mode = MODE_LOCATION;
    private int axisColor;
    private int gridColor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        barChart = findViewById(R.id.barChart);
        lineChart = findViewById(R.id.lineChart);
        tvChartTitle = findViewById(R.id.tvChartTitle);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvReportRange = findViewById(R.id.tvReportRange);
        tvTrend = findViewById(R.id.tvTrend);
        tvStatCount = findViewById(R.id.tvStatCount);
        tvStatLocations = findViewById(R.id.tvStatLocations);
        tvStatAvg = findViewById(R.id.tvStatAvg);
        tvStatMax = findViewById(R.id.tvStatMax);

        axisColor = MaterialColors.getColor(
                barChart, com.google.android.material.R.attr.colorOnSurfaceVariant);
        gridColor = MaterialColors.getColor(
                barChart, com.google.android.material.R.attr.colorOutlineVariant);

        setupBarChart();
        setupLineChart();

        MaterialButtonToggleGroup toggleMode = findViewById(R.id.toggleMode);
        toggleMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            mode = (checkedId == R.id.btnModeTime) ? MODE_TIME : MODE_LOCATION;
            render();
        });

        loadRecords();
    }

    /* ---------------- Data ---------------- */

    private void loadRecords() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        // Report guna semua rekod, sama seperti Dashboard dan History
        Query query = db.collection("haze_records");

        query.get()
                .addOnSuccessListener(snapshot -> {
                    records.clear();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        HazeRecord record = doc.toObject(HazeRecord.class);
                        if (record == null) continue;
                        if (record.getRecordId() == null || record.getRecordId().isEmpty()) {
                            record.setRecordId(doc.getId());
                        }
                        records.add(record);
                    }
                    // Susun ikut tarikh + masa (lama -> baharu)
                    Collections.sort(records, (a, b) -> Long.compare(toMillis(a), toMillis(b)));
                    render();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to load report: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                    render();
                });
    }

    private long toMillis(HazeRecord r) {
        String raw = ((r.getDate() != null ? r.getDate() : "") + " "
                + (r.getTime() != null ? r.getTime() : "")).trim();
        for (String pattern : DATE_PATTERNS) {
            try {
                SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.US);
                format.setLenient(false);
                Date parsed = format.parse(raw);
                if (parsed != null) return parsed.getTime();
            } catch (ParseException ignored) {
                // cuba format seterusnya
            }
        }
        return 0L;
    }

    /* ---------------- Paparan ---------------- */

    private void render() {
        updateSummary();

        if (records.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            barChart.setVisibility(View.GONE);
            lineChart.setVisibility(View.GONE);
            tvChartTitle.setText("API readings");
            return;
        }

        tvEmpty.setVisibility(View.GONE);
        if (mode == MODE_TIME) {
            barChart.setVisibility(View.GONE);
            lineChart.setVisibility(View.VISIBLE);
            renderOverTime();
        } else {
            lineChart.setVisibility(View.GONE);
            barChart.setVisibility(View.VISIBLE);
            renderByLocation();
        }
    }

    /** Bandingkan lokasi: ambil bacaan TERAKHIR bagi setiap lokasi. */
    private void renderByLocation() {
        Map<String, HazeRecord> latestByLocation = new LinkedHashMap<>();
        for (HazeRecord r : records) {
            latestByLocation.put(locationLabel(r), r); // rekod kemudian menimpa
        }

        List<Map.Entry<String, HazeRecord>> sorted =
                new ArrayList<>(latestByLocation.entrySet());
        Collections.sort(sorted, (a, b) ->
                Integer.compare(b.getValue().getApiReading(), a.getValue().getApiReading()));

        List<BarEntry> entries = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        for (int i = 0; i < sorted.size(); i++) {
            HazeRecord r = sorted.get(i).getValue();
            int api = r.getApiReading();
            entries.add(new BarEntry(i, api));
            colors.add(HazeUtils.getColor(api));
            labels.add(shorten(sorted.get(i).getKey(), 16));
        }

        BarDataSet set = new BarDataSet(entries, "Latest API");
        set.setColors(colors);
        set.setValueTextColor(axisColor);
        set.setValueTextSize(10f);
        set.setHighLightColor(axisColor);

        BarData data = new BarData(set);
        data.setBarWidth(0.6f);
        barChart.setData(data);
        barChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        barChart.getXAxis().setLabelCount(labels.size(), false);
        barChart.getXAxis().setLabelRotationAngle(-40f);
        barChart.getXAxis().setAvoidFirstLastClipping(true);
        barChart.setExtraBottomOffset(30f);
        barChart.setFitBars(true);
        barChart.animateY(500);
        barChart.invalidate();

        tvChartTitle.setText("Latest API by location — higher is worse ("
                + labels.size() + " locations)");
    }

    /** Kesan perubahan: semua bacaan disusun ikut masa. */
    private void renderOverTime() {
        List<Entry> entries = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        for (int i = 0; i < records.size(); i++) {
            HazeRecord r = records.get(i);
            entries.add(new Entry(i, r.getApiReading()));
            colors.add(HazeUtils.getColor(r.getApiReading()));
            labels.add(shortDate(r));
        }

        LineDataSet set = new LineDataSet(entries, "API");
        set.setColor(ContextCompat.getColor(this, R.color.light_primary));
        set.setLineWidth(2.5f);
        set.setMode(LineDataSet.Mode.LINEAR);
        set.setCircleRadius(4f);
        set.setCircleColors(colors);
        set.setDrawCircleHole(false);
        set.setValueTextColor(axisColor);
        set.setValueTextSize(9f);
        set.setHighLightColor(axisColor);

        lineChart.setData(new LineData(set));
        XAxis x = lineChart.getXAxis();
        x.setValueFormatter(new IndexAxisValueFormatter(labels));
        x.setLabelCount(Math.min(labels.size(), 6), false);
        x.setLabelRotationAngle(-40f);
        lineChart.animateX(500);
        lineChart.invalidate();

        tvChartTitle.setText("API over time — " + labels.size() + " readings");
    }

    private void updateSummary() {
        if (records.isEmpty()) {
            tvStatCount.setText("0");
            tvStatLocations.setText("0");
            tvStatAvg.setText("—");
            tvStatMax.setText("Highest: —");
            tvReportRange.setText("Period: —");
            tvTrend.setText("Add haze records from the Dashboard to generate this report.");
            return;
        }

        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        int sum = 0;
        String maxLocation = "";
        Set<String> locations = new HashSet<>();

        for (HazeRecord r : records) {
            int api = r.getApiReading();
            sum += api;
            min = Math.min(min, api);
            if (api > max) {
                max = api;
                maxLocation = locationLabel(r);
            }
            locations.add(locationLabel(r));
        }

        tvStatCount.setText(String.valueOf(records.size()));
        tvStatLocations.setText(String.valueOf(locations.size()));
        tvStatAvg.setText(String.format(Locale.US, "%.1f", sum / (double) records.size()));
        tvStatMax.setText("Highest: " + max + " API · " + shorten(maxLocation, 22)
                + "  (min " + min + ")");
        tvReportRange.setText("Period: " + shortDate(records.get(0))
                + "  →  " + shortDate(records.get(records.size() - 1)));

        HazeRecord latest = records.get(records.size() - 1);
        if (records.size() < 2) {
            tvTrend.setText("Latest vs previous: add another reading to compare.");
            return;
        }

        HazeRecord previous = records.get(records.size() - 2);
        int diff = latest.getApiReading() - previous.getApiReading();

        String direction;
        if (diff > 0) direction = "▲ Worsening";
        else if (diff < 0) direction = "▼ Improving";
        else direction = "► No change";

        String signedDiff = (diff > 0 ? "+" : "") + diff;
        tvTrend.setText(String.format(Locale.US,
                "Latest vs previous: %s (%s API) · %s → %s",
                direction,
                signedDiff,
                HazeUtils.getStatus(previous.getApiReading()),
                HazeUtils.getStatus(latest.getApiReading())));
    }

    /* ---------------- Tetapan carta ---------------- */

    private void setupBarChart() {
        barChart.getDescription().setEnabled(false);
        barChart.getLegend().setEnabled(false);
        barChart.setDrawGridBackground(false);
        barChart.setDrawBarShadow(false);
        barChart.setNoDataText("No readings yet");
        barChart.getAxisRight().setEnabled(false);
        barChart.getAxisLeft().setAxisMinimum(0f);
        barChart.getAxisLeft().setTextColor(axisColor);
        barChart.getAxisLeft().setGridColor(gridColor);

        XAxis x = barChart.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setGranularity(1f);
        x.setDrawGridLines(false);
        x.setTextColor(axisColor);
        x.setTextSize(9f);
    }

    private void setupLineChart() {
        lineChart.getDescription().setEnabled(false);
        lineChart.getLegend().setEnabled(false);
        lineChart.setDrawGridBackground(false);
        lineChart.setNoDataText("No readings yet");
        lineChart.getAxisRight().setEnabled(false);
        lineChart.getAxisLeft().setAxisMinimum(0f);
        lineChart.getAxisLeft().setTextColor(axisColor);
        lineChart.getAxisLeft().setGridColor(gridColor);

        lineChart.getAxisLeft().addLimitLine(makeLimitLine(100f, "Unhealthy"));
        lineChart.getAxisLeft().addLimitLine(makeLimitLine(200f, "Very unhealthy"));
        lineChart.getAxisLeft().addLimitLine(makeLimitLine(300f, "Hazardous"));

        XAxis x = lineChart.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setGranularity(1f);
        x.setDrawGridLines(false);
        x.setTextColor(axisColor);
        x.setTextSize(9f);
        x.setAvoidFirstLastClipping(true);

        lineChart.setExtraBottomOffset(26f);
    }

    private LimitLine makeLimitLine(float value, String label) {
        LimitLine line = new LimitLine(value, label);
        line.setLineColor(gridColor);
        line.setLineWidth(1f);
        line.enableDashedLine(10f, 6f, 0f);
        line.setLabelPosition(LimitLine.LimitLabelPosition.RIGHT_TOP);
        line.setTextColor(axisColor);
        line.setTextSize(8f);
        return line;
    }

    /* ---------------- Helper ---------------- */

    private String locationLabel(HazeRecord r) {
        String loc = r.getLocationName() != null ? r.getLocationName().trim() : "";
        String state = r.getState() != null ? r.getState().trim() : "";
        if (loc.isEmpty()) return state.isEmpty() ? "Unknown" : state;
        return state.isEmpty() ? loc : loc + ", " + state;
    }

    private String shortDate(HazeRecord r) {
        String date = r.getDate() != null ? r.getDate().trim() : "";
        String time = r.getTime() != null ? r.getTime().trim() : "";
        String normalized = date;
        try {
            Date parsed = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date);
            if (parsed != null) {
                normalized = new SimpleDateFormat("dd/MM", Locale.US).format(parsed);
            }
        } catch (ParseException ignored) {
            // kekalkan format asal
        }
        return (normalized + " " + time).trim();
    }

    private String shorten(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 1) + "...";
    }
}