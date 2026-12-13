package com.example.smartbudget;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import java.util.Locale;

/**
 * GPS / Location sensor (Stage 3): gets the place where an expense was made.
 * It first tries the last known location, then waits (max 8 seconds) for a new one.
 */
public class LocationHelper {

    public interface Callback {
        /** locationText is "latitude,longitude" or null if the location is not available. */
        void onResult(String locationText);
    }

    public static boolean hasPermission(Context c) {
        return ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private static String format(Location l) {
        return String.format(Locale.US, "%.5f,%.5f", l.getLatitude(), l.getLongitude());
    }

    @SuppressLint("MissingPermission")
    public static void fetch(Context context, final Callback callback) {
        final LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null || !hasPermission(context)) {
            callback.onResult(null);
            return;
        }

        // 1) last known location
        Location best = null;
        try {
            for (String provider : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getAccuracy() < best.getAccuracy())) {
                    best = l;
                }
            }
        } catch (SecurityException e) {
            callback.onResult(null);
            return;
        }
        if (best != null) {
            callback.onResult(format(best));
            return;
        }

        // 2) wait for a fresh location
        boolean gps = lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
        boolean network = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        if (!gps && !network) {
            callback.onResult(null);
            return;
        }

        final boolean[] done = {false};
        final Handler handler = new Handler(Looper.getMainLooper());

        final LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (!done[0]) {
                    done[0] = true;
                    lm.removeUpdates(this);
                    callback.onResult(format(location));
                }
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {
            }

            @Override
            public void onProviderEnabled(String provider) {
            }

            @Override
            public void onProviderDisabled(String provider) {
            }
        };

        try {
            if (gps) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0, listener, Looper.getMainLooper());
            }
            if (network) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 0, 0, listener, Looper.getMainLooper());
            }
        } catch (SecurityException e) {
            callback.onResult(null);
            return;
        }

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!done[0]) {
                    done[0] = true;
                    lm.removeUpdates(listener);
                    callback.onResult(null);
                }
            }
        }, 8000);
    }
}
