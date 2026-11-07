package com.kakao.maps.open.android.navigation;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import com.kakao.maps.open.android.BuildConfig;
import com.kakao.maps.open.android.R;
import com.kakaomobility.knsdk.map.knmapview.KNMapView;
import dev.klyves.pleos.kakaonavi.*;
import dev.klyves.pleos.location.*;
import java.util.Locale;

/** Application layout consuming the same engine and location owner as Gildongi. */
public class CustomNaviActivity extends AppCompatActivity {
    private KakaoNavigator navigator;
    private PleosLocationClient location;
    private FrameLayout container;
    private KNMapView map;
    private TextView status, locationStatus, maneuver, road, remaining;
    private Button start, stop, follow, overview;
    private boolean active, pendingStart;
    private final NavigationDestination destination =
            new NavigationDestination("판교역", 37.394660, 127.111182);

    @Override protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        setContentView(R.layout.activity_custom_navi);
        status = findViewById(R.id.custom_navi_status);
        locationStatus = findViewById(R.id.custom_navi_location);
        maneuver = findViewById(R.id.custom_navi_maneuver);
        road = findViewById(R.id.custom_navi_road);
        remaining = findViewById(R.id.custom_navi_remaining);
        container = findViewById(R.id.custom_navi_container);
        start = findViewById(R.id.custom_navi_start);
        stop = findViewById(R.id.custom_navi_stop);
        follow = findViewById(R.id.custom_navi_follow);
        overview = findViewById(R.id.custom_navi_overview);
        findViewById(R.id.custom_navi_back).setOnClickListener(v -> finish());
        navigator = new KakaoNavigator(this, BuildConfig.KAKAO_NATIVE_APP_KEY, BuildConfig.VERSION_NAME, this::render);
        location = new PleosLocationClient(this, new PleosLocationClient.Listener() {
            @Override public void onState(LocationState state) {
                if (state.fix != null && state.phase == LocationState.Phase.AVAILABLE) {
                    locationStatus.setText(String.format(Locale.US, "Pleos GPS %d회 · %.6f, %.6f",
                            state.updateCount, state.fix.latitude, state.fix.longitude));
                    navigator.updateLocation(state.fix);
                    tryNavigate();
                } else locationStatus.setText("Pleos GPS · " + state.phase);
            }
        });
        start.setOnClickListener(v -> {
            pendingStart = true;
            if (!hasPermissions()) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION, PleosLocationClient.PERMISSION}, 421);
            } else {
                if (navigator.getState().phase == NavigationState.Phase.ERROR) { navigator.stop(); navigator.start(); }
                location.startUpdates();
                location.getLastKnownLocation();
                tryNavigate();
            }
        });
        stop.setOnClickListener(v -> { pendingStart = false; navigator.stopGuidance(); });
        follow.setOnClickListener(v -> navigator.followLocation());
        overview.setOnClickListener(v -> navigator.showOverview());
    }

    private boolean hasPermissions() {
        return checkSelfPermission(PleosLocationClient.PERMISSION) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void tryNavigate() {
        if (pendingStart && location.getState().phase == LocationState.Phase.AVAILABLE
                && navigator.getState().mapReady) {
            pendingStart = false;
            navigator.navigate(destination);
        }
    }

    private void render(NavigationState state) {
        if (!active) return;
        status.setText("공통 내비게이션 · " + state.phase + (state.error == NavigationState.Error.NONE ? "" : " · " + state.error));
        if (map == null && state.phase == NavigationState.Phase.READY) {
            map = new KNMapView(this);
            container.addView(map, new FrameLayout.LayoutParams(-1, -1));
            navigator.attachMap(map, false);
        }
        start.setEnabled(state.phase != NavigationState.Phase.ROUTING && state.phase != NavigationState.Phase.GUIDING);
        stop.setEnabled(state.phase == NavigationState.Phase.ROUTING || state.phase == NavigationState.Phase.GUIDING || pendingStart);
        follow.setEnabled(state.mapReady);
        overview.setEnabled(state.phase == NavigationState.Phase.GUIDING);
        maneuver.setText(state.directionCode.isEmpty() ? "목적지를 확인하고 안내를 시작하세요" : state.directionCode + " " + state.directionNames);
        road.setText(state.roadName);
        remaining.setText(state.remainingMeters >= 0 ? String.format(Locale.KOREA,
                "%.1f km · %d분", state.remainingMeters / 1000.0, (state.remainingSeconds + 59) / 60) : "목적지: 판교역");
        tryNavigate();
    }

    @Override protected void onStart() {
        super.onStart();
        active = true;
        if (hasPermissions()) {
            navigator.start();
            location.startUpdates();
            location.getLastKnownLocation();
        }
    }
    @Override protected void onStop() {
        active = false;
        pendingStart = false;
        location.release();
        navigator.stop();
        if (map != null) {
            navigator.detachMap(map);
            container.removeView(map);
            map.onHostActivityDestroyed();
            map = null;
        }
        super.onStop();
    }
    @Override public void onRequestPermissionsResult(int code, @NonNull String[] permissions, @NonNull int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == 421 && active && hasPermissions()) {
            navigator.start();
            location.startUpdates();
            location.getLastKnownLocation();
            tryNavigate();
        }
    }
}
