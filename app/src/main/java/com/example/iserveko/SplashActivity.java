package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_splash);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            String savedEmail = SessionManager.getEmail(SplashActivity.this, "").trim();
            if (!savedEmail.isEmpty()) {
                boolean isOfficial = SessionManager.isOfficial(SplashActivity.this, false);
                Intent intent;
                if (isOfficial) {
                    intent = new Intent(SplashActivity.this, OfficialDashboardActivity.class);
                } else {
                    intent = new Intent(SplashActivity.this, ResidentDashboardActivity.class);
                }
                intent.putExtra("EMAIL", savedEmail);
                startActivity(intent);
            } else {
                Intent intent = new Intent(SplashActivity.this, MainActivity.class);
                startActivity(intent);
            }
            finish();
        }, 1800);
    }
}
