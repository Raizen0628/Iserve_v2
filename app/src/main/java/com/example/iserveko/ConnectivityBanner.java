package com.example.iserveko;

import android.content.Context;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

public final class ConnectivityBanner {
    private ConnectivityBanner() {}

    public static void attach(Context context, ViewGroup contentRoot) {
        if (contentRoot == null) return;

        TextView banner = new TextView(context);
        banner.setText(context.getString(R.string.no_internet_connection));
        banner.setTextColor(Color.WHITE);
        banner.setTextSize(13);
        banner.setGravity(Gravity.CENTER);
        banner.setPadding(16, 8, 16, 8);
        banner.setBackgroundColor(Color.rgb(183, 110, 0));
        banner.setVisibility(View.GONE);
        banner.setContentDescription(context.getString(R.string.no_internet_connection));
        contentRoot.addView(banner, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        ConnectivityManager manager =
                (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) return;

        ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
            private void update() {
                banner.post(() -> banner.setVisibility(
                        isOnline(manager) ? View.GONE : View.VISIBLE));
            }

            @Override
            public void onAvailable(@NonNull Network network) {
                update();
            }

            @Override
            public void onLost(@NonNull Network network) {
                update();
            }
        };

        banner.setVisibility(isOnline(manager) ? View.GONE : View.VISIBLE);
        manager.registerDefaultNetworkCallback(callback);

        if (context instanceof LifecycleOwner) {
            ((LifecycleOwner) context).getLifecycle().addObserver(
                    new DefaultLifecycleObserver() {
                        @Override
                        public void onDestroy(@NonNull LifecycleOwner owner) {
                            manager.unregisterNetworkCallback(callback);
                            contentRoot.removeView(banner);
                            owner.getLifecycle().removeObserver(this);
                        }
                    });
        }
    }

    private static boolean isOnline(ConnectivityManager manager) {
        Network network = manager.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }
}