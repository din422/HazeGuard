package com.example.hazeguard;

import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class RegisterActivity extends AppCompatActivity implements SensorEventListener {

    private static final float DARK_BELOW_LUX = 20f;
    private static final float LIGHT_ABOVE_LUX = 40f;

    private TextInputEditText etName, etEmail, etPassword, etConfirm;
    private Button btnRegister;
    private ProgressBar progressBar;
    private TextView tvTitle, tvSubtitle, tvGoLogin, tvLux;
    private LinearLayout rootLayout;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private SensorManager sensorManager;
    private Sensor lightSensor;
    private boolean isDarkMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirm = findViewById(R.id.etConfirm);
        btnRegister = findViewById(R.id.btnRegister);
        progressBar = findViewById(R.id.progressBar);
        tvTitle = findViewById(R.id.tvTitle);
        tvSubtitle = findViewById(R.id.tvSubtitle);
        tvGoLogin = findViewById(R.id.tvGoLogin);
        tvLux = findViewById(R.id.tvLux);
        rootLayout = findViewById(R.id.rootLayout);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT);
        if (lightSensor == null) {
            tvLux.setText("Light sensor not available on this device");
        }

        btnRegister.setOnClickListener(v -> registerUser());
        tvGoLogin.setOnClickListener(v -> finish()); // kembali ke Login
    }

    private String text(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private void registerUser() {
        String name = text(etName);
        String email = text(etEmail);
        String password = text(etPassword);
        String confirm = text(etConfirm);

        if (TextUtils.isEmpty(name)) {
            etName.setError("Name is required"); etName.requestFocus(); return;
        }
        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Email is required"); etEmail.requestFocus(); return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Please enter a valid email"); etEmail.requestFocus(); return;
        }
        if (password.length() < 6) {
            etPassword.setError("Password must be at least 6 characters");
            etPassword.requestFocus(); return;
        }
        if (!password.equals(confirm)) {
            etConfirm.setError("Passwords do not match"); etConfirm.requestFocus(); return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnRegister.setEnabled(false);

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    String uid = result.getUser().getUid();

                    // Simpan profil ke Firestore: users/{uid}
                    Map<String, Object> user = new HashMap<>();
                    user.put("uid", uid);
                    user.put("name", name);
                    user.put("email", email);
                    user.put("createdAt", FieldValue.serverTimestamp());

                    db.collection("users").document(uid).set(user)
                            .addOnSuccessListener(v -> {
                                progressBar.setVisibility(View.GONE);
                                Toast.makeText(this, "Account created. Welcome, " + name + "!",
                                        Toast.LENGTH_SHORT).show();
                                Intent intent = new Intent(RegisterActivity.this, DashboardActivity.class);
                                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                startActivity(intent);
                                finish();
                            })
                            .addOnFailureListener(e -> showError("Could not save profile: " + e.getMessage()));
                })
                .addOnFailureListener(e -> showError("Registration failed: " + e.getMessage()));
    }

    private void showError(String msg) {
        progressBar.setVisibility(View.GONE);
        btnRegister.setEnabled(true);
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    // ---------- Sensor cahaya ----------

    @Override
    protected void onResume() {
        super.onResume();
        if (lightSensor != null) {
            sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_LIGHT) return;
        float lux = event.values[0];
        tvLux.setText("Ambient light: " + (int) lux + " lx");
        if (!isDarkMode && lux < DARK_BELOW_LUX) applyTheme(true);
        else if (isDarkMode && lux > LIGHT_ABOVE_LUX) applyTheme(false);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    private void applyTheme(boolean dark) {
        isDarkMode = dark;
        int bg = ContextCompat.getColor(this, dark ? R.color.bg_dark : R.color.bg_light);
        int text = ContextCompat.getColor(this, dark ? R.color.text_light : R.color.text_dark);
        int link = ContextCompat.getColor(this, dark ? R.color.accent : R.color.primary);
        rootLayout.setBackgroundColor(bg);
        tvTitle.setTextColor(text);
        tvSubtitle.setTextColor(text);
        tvLux.setTextColor(text);
        tvGoLogin.setTextColor(link);
    }
}