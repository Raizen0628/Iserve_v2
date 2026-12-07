package com.example.iserveko;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

public class ConsentActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 48, 32, 32);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("Privacy and consent");
        title.setTextSize(24);
        title.setTextColor(Color.rgb(20, 90, 55));
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView notice = new TextView(this);
        notice.setText("IServeKo uses your account information to provide barangay services. "
                + "Your information is handled for service delivery under the Philippine Data Privacy Act.");
        notice.setTextSize(16);
        notice.setTextColor(Color.DKGRAY);
        notice.setPadding(0, 24, 0, 24);
        root.addView(notice, new LinearLayout.LayoutParams(-1, -2));

        CheckBox location = new CheckBox(this);
        location.setText("Allow location tracking for Ronda patrol requests");
        location.setMinHeight(48);
        root.addView(location, new LinearLayout.LayoutParams(-1, -2));

        MaterialButton howTo = new MaterialButton(this);
        howTo.setText("How to use");
        howTo.setOnClickListener(v -> startActivity(new Intent(this, HowToUseActivity.class)));
        root.addView(howTo, new LinearLayout.LayoutParams(-1, -2));

        MaterialButton accept = new MaterialButton(this);
        accept.setText("Accept and continue");
        accept.setOnClickListener(v -> {
            ConsentManager.save(this, location.isChecked());
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
        });
        root.addView(accept, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
    }
}