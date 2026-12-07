package com.example.iserveko;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class HowToUseActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 48, 32, 32);
        root.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("How to use IServeKo");
        title.setTextSize(24);
        title.setTextColor(Color.rgb(20, 90, 55));
        root.addView(title);

        TextView guide = new TextView(this);
        guide.setText("Residents\n\n"
                + "• Submit document, meeting, borrowing, complaint, report, and Ronda requests.\n"
                + "• Track request status and read official remarks.\n"
                + "• Use Emergency Services for hotline contacts.\n\n"
                + "Barangay officials\n\n"
                + "• Review and update resident requests.\n"
                + "• Manage announcements, emergency contacts, and inventory.\n"
                + "• Review activity logs and resident profiles.");
        guide.setTextSize(16);
        guide.setTextColor(Color.DKGRAY);
        guide.setPadding(0, 24, 0, 24);
        root.addView(guide);

        TextView back = new TextView(this);
        back.setText("Back");
        back.setTextSize(16);
        back.setTextColor(Color.rgb(20, 90, 55));
        back.setGravity(Gravity.CENTER);
        back.setMinHeight(48);
        back.setOnClickListener(v -> finish());
        root.addView(back);

        setContentView(root);
    }
}