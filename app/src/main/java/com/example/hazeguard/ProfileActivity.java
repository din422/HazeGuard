package com.example.hazeguard;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.hazeguard.model.HazeRecord;
import com.example.hazeguard.utils.HazeUtils;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Locale;

public class ProfileActivity extends AppCompatActivity {

    private TextView tvName, tvEmail, tvMemberSince, tvTotalRecords, tvHighestApi;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvName = findViewById(R.id.tvName);
        tvEmail = findViewById(R.id.tvEmail);
        tvMemberSince = findViewById(R.id.tvMemberSince);
        tvTotalRecords = findViewById(R.id.tvTotalRecords);
        tvHighestApi = findViewById(R.id.tvHighestApi);
        MaterialButton btnLogout = findViewById(R.id.btnLogout);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {          // tiada sesi: kembali ke Login
            goToLogin();
            return;
        }

        tvEmail.setText(user.getEmail());
        loadProfile(user.getUid());
        loadStats(user.getUid());

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Toast.makeText(this, "Logged out", Toast.LENGTH_SHORT).show();
            goToLogin();
        });
    }

    // Baca nama & tarikh daftar dari koleksi users/{uid}
    private void loadProfile(String uid) {
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    String name = doc.getString("name");
                    tvName.setText(name != null ? name : "HazeGuard User");
                    Timestamp createdAt = doc.getTimestamp("createdAt");
                    if (createdAt != null) {
                        String date = new SimpleDateFormat("dd MMM yyyy", Locale.US)
                                .format(createdAt.toDate());
                        tvMemberSince.setText("Member since " + date);
                    }
                })
                .addOnFailureListener(e -> tvName.setText("HazeGuard User"));
    }

    // Kira rekod jerebu yang ditambah oleh pengguna ini
    private void loadStats(String uid) {
        FirebaseFirestore.getInstance().collection("haze_records")
                .whereEqualTo("userId", uid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    int count = 0, highest = -1;
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        HazeRecord r = doc.toObject(HazeRecord.class);
                        if (r == null) continue;
                        count++;
                        highest = Math.max(highest, r.getApiReading());
                    }
                    tvTotalRecords.setText("Records added: " + count);
                    if (highest >= 0) {
                        tvHighestApi.setText("Highest API recorded: " + highest
                                + " (" + HazeUtils.getStatus(highest) + ")");
                    } else {
                        tvHighestApi.setText("Highest API recorded: -");
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to load stats: " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
    }

    private void goToLogin() {
        Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);   // explicit intent
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
