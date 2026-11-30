package com.example.iserveko;

import android.content.Context;
import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;

/**
 * Geofencing boundary definition and point-in-polygon helper.
 * Coordinates define the barangay boundary polygon. Easily editable.
 */
public final class BarangayGeofence {
    public static final String BARANGAY_NAME = "Barangay Hall Area";
    public static final String HOTLINE_MESSAGE =
            "The selected location falls outside our Barangay jurisdiction.\n\n" +
            "Please contact the neighboring Barangay or City Hotline for immediate assistance:\n\n" +
            "• National Emergency Hotline: 911\n" +
            "• Lipa City Police Station: 0998-598-5711 / 0905-241-1123\n" +
            "• Lipa City CDRRMO: 0960-938-1616 / (043) 756-0245\n" +
            "• Lipa City Fire Station: 0922-386-3536";

    // Default center point for initial map view (e.g., Barangay Hall)
    public static final double DEFAULT_LAT = 13.9419;
    public static final double DEFAULT_LNG = 121.1644;

    // Define polygon boundary points (latitude, longitude)
    // Easily configurable / editable
    public static final List<Point> BOUNDARY_POLYGON = new ArrayList<>();

    static {
        // Barangay bounding polygon around Lipa City center / Barangay coverage
        BOUNDARY_POLYGON.add(new Point(13.9700, 121.1300));
        BOUNDARY_POLYGON.add(new Point(13.9700, 121.2000));
        BOUNDARY_POLYGON.add(new Point(13.9100, 121.2000));
        BOUNDARY_POLYGON.add(new Point(13.9100, 121.1300));
    }

    public static class Point {
        public final double lat;
        public final double lng;

        public Point(double lat, double lng) {
            this.lat = lat;
            this.lng = lng;
        }
    }

    private BarangayGeofence() {}

    /**
     * Ray-casting algorithm to test if a point is inside the barangay polygon.
     */
    public static boolean isInsideBarangay(double lat, double lng) {
        if (lat == 0.0 && lng == 0.0) {
            return false;
        }
        if (BOUNDARY_POLYGON.size() < 3) {
            return true; // If no polygon set, assume valid
        }

        boolean inside = false;
        int n = BOUNDARY_POLYGON.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            Point pi = BOUNDARY_POLYGON.get(i);
            Point pj = BOUNDARY_POLYGON.get(j);

            if (((pi.lat > lat) != (pj.lat > lat)) &&
                (lng < (pj.lng - pi.lng) * (lat - pi.lat) / (pj.lat - pi.lat) + pi.lng)) {
                inside = !inside;
            }
        }
        return inside;
    }

    /**
     * Shows an alert dialog advising resident that the location is outside barangay jurisdiction.
     * Does not block the app, only the submission.
     */
    public static void showOutOfJurisdictionAlert(Context context) {
        new AlertDialog.Builder(context)
                .setTitle("Outside Barangay Jurisdiction")
                .setMessage(HOTLINE_MESSAGE)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setPositiveButton("Understood", null)
                .show();
    }
}
