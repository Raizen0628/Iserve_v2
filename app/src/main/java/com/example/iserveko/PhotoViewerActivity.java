package com.example.iserveko;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Fullscreen viewer for Base64 photos.
 */
public class PhotoViewerActivity extends AppCompatActivity {
    public static Bitmap sBitmapToDisplay = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_photo_viewer);

        ImageView imgFullScreen = findViewById(R.id.imgFullScreen);
        findViewById(R.id.btnCloseViewer).setOnClickListener(v -> finish());

        if (sBitmapToDisplay != null) {
            imgFullScreen.setImageBitmap(sBitmapToDisplay);
        } else {
            String b64 = getIntent().getStringExtra("BASE64");
            if (b64 != null && !b64.isEmpty()) {
                Bitmap bmp = ImageCompressUtil.decodeBase64ToBitmap(b64);
                if (bmp != null) imgFullScreen.setImageBitmap(bmp);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        sBitmapToDisplay = null;
    }
}
