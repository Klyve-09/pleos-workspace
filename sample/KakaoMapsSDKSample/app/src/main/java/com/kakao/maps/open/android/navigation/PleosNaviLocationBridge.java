package com.kakao.maps.open.android.navigation;

import android.content.Context;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import ai.pleos.playground.location.fused.FusedLocation;
import ai.pleos.playground.location.fused.listener.FusedLocationListener;
import ai.pleos.playground.location.fused.model.LocationData;

import com.kakaomobility.knsdk.common.gps.KNGPSManager;

/** Receives vehicle fixes from Pleos, never from Google's FusedLocationProviderClient. */
final class PleosNaviLocationBridge {
    interface Callback {
        void onLocation(LocationData location, long count);
        void onLocationError(String message);
    }

    private final FusedLocation client;
    private final Callback callback;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean started;
    private boolean subscribed;
    private LocationData latest;
    private LocationData previous;
    private long receivedAt;
    private long count;

    private final FusedLocationListener listener = new FusedLocationListener() {
        @Override public void onChanged(LocationData location) {
            main.post(() -> {
                if (!started) return;
                if (location == null) {
                    if (latest == null) callback.onLocationError("Pleos GPS 위치를 기다리고 있습니다.");
                    return;
                }
                if (!Double.isFinite(location.getLatitude()) || !Double.isFinite(location.getLongitude())
                        || Math.abs(location.getLatitude()) > 90 || Math.abs(location.getLongitude()) > 180) {
                    callback.onLocationError("Pleos에서 유효하지 않은 좌표를 받았습니다.");
                    return;
                }
                if (latest != null && location.getTimestampMillis() < latest.getTimestampMillis()) return;
                previous = latest;
                latest = location;
                receivedAt = SystemClock.elapsedRealtime();
                callback.onLocation(location, ++count);
            });
        }

        @Override public void onError(Exception exception) {
            main.post(() -> {
                if (started) callback.onLocationError("Pleos GPS: " + exception.getClass().getSimpleName());
            });
        }
    };

    PleosNaviLocationBridge(Context context, Callback callback) {
        client = new FusedLocation(context.getApplicationContext());
        this.callback = callback;
    }

    void start() {
        if (started) return;
        if (!client.isSupported()) {
            callback.onLocationError("Pleos FusedLocation을 지원하는 환경에서 실행해 주세요.");
            return;
        }
        started = true;
        try {
            client.initialize();
            subscribe(0);
        } catch (RuntimeException error) {
            stop();
            callback.onLocationError("Pleos GPS 초기화 실패: " + error.getClass().getSimpleName());
        }
    }

    private void subscribe(int attempt) {
        if (!started) return;
        try {
            if (!subscribed) {
                client.registerFusedLocationCallback(listener);
                subscribed = true;
            }
            client.getLastKnownLocation(listener);
        } catch (RuntimeException error) {
            if (attempt < 10) main.postDelayed(() -> subscribe(attempt + 1), 500);
            else callback.onLocationError("Pleos 위치 서비스에 연결하지 못했습니다. 다시 시도해 주세요.");
        }
    }

    LocationData getFreshLocation() {
        return latest != null && SystemClock.elapsedRealtime() - receivedAt <= 15_000 ? latest : null;
    }

    void feed(KNGPSManager gpsManager) {
        LocationData fix = getFreshLocation();
        if (fix == null || gpsManager == null) return;
        float speed = 0;
        if (previous != null) {
            long delta = fix.getTimestampMillis() - previous.getTimestampMillis();
            if (delta > 0 && delta <= 15_000) {
                float[] distance = new float[1];
                Location.distanceBetween(previous.getLatitude(), previous.getLongitude(),
                        fix.getLatitude(), fix.getLongitude(), distance);
                float estimate = distance[0] * 1000 / delta;
                // Ignore jumps such as an emulator geo-fix, rather than reporting impossible speed.
                if (estimate <= 100) speed = estimate;
            }
        }
        float heading = Float.isFinite(fix.getHeading()) ? (fix.getHeading() % 360 + 360) % 360 : 0;
        // Pleos 1.1.3 supplies confidence, not accuracy in meters. Do not reinterpret it as accuracy.
        // These conservative accuracy estimates are demo defaults; speed is estimated from fixes.
        gpsManager.setExternalGps(fix.getTimestampMillis(), fix.getLatitude(), fix.getLongitude(),
                Double.isFinite(fix.getAltitude()) ? fix.getAltitude() : 0,
                speed, heading, 30f, 10f, 45f, null);
    }

    void stop() {
        started = false;
        main.removeCallbacksAndMessages(null);
        if (subscribed) {
            try {
                client.unregisterFusedLocationCallback(listener);
            } catch (RuntimeException ignored) {
                // The remote service may already be disconnected.
            }
            subscribed = false;
        }
        try {
            client.release();
        } catch (RuntimeException ignored) {
            // No connection remains to release when initialization failed.
        }
        latest = null;
        previous = null;
    }
}
