package com.kakao.maps.open.android.navigation;

import android.Manifest;
import android.graphics.RectF;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import ai.pleos.playground.location.fused.model.LocationData;

import com.kakao.maps.open.android.BuildConfig;
import com.kakao.maps.open.android.MapApplication;
import com.kakao.maps.open.android.R;
import com.kakaomobility.knsdk.KNLanguageType;
import com.kakaomobility.knsdk.KNRGCode;
import com.kakaomobility.knsdk.common.util.FloatPoint;
import com.kakaomobility.knsdk.common.gps.KNGPSData;
import com.kakaomobility.knsdk.map.knmapview.KNMapView;
import com.kakaomobility.knsdk.map.knmaprenderer.objects.KNMapCameraUpdate;
import com.kakaomobility.knsdk.map.knmaprenderer.objects.KNMapCoordinateRegion;
import com.kakaomobility.knsdk.map.uicustomsupport.renewal.theme.base.KNMapTheme;
import com.kakaomobility.knsdk.guidance.knguidance.routeguide.objects.KNDirection;
import com.kakaomobility.knsdk.KNRoutePriority;
import com.kakaomobility.knsdk.KNSDK;
import com.kakaomobility.knsdk.common.objects.KNError;
import com.kakaomobility.knsdk.common.objects.KNPOI;
import com.kakaomobility.knsdk.common.util.DoublePoint;
import com.kakaomobility.knsdk.common.util.IntPoint;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuidance;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuidance_GuideStateDelegate;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuidance_LocationGuideDelegate;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuidance_RouteGuideDelegate;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuideRouteChangeReason;
import com.kakaomobility.knsdk.guidance.knguidance.common.KNLocation;
import com.kakaomobility.knsdk.guidance.knguidance.locationguide.KNGuide_Location;
import com.kakaomobility.knsdk.guidance.knguidance.routeguide.KNGuide_Route;
import com.kakaomobility.knsdk.guidance.knguidance.routeguide.objects.KNMultiRouteInfo;
import com.kakaomobility.knsdk.trip.kntrip.KNTrip;
import com.kakaomobility.knsdk.trip.kntrip.knroute.KNRoute;

import java.util.ArrayList;
import java.util.Collections;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import kotlin.Unit;

/** Core SDK example: KNMapView + KNGuidance, with application-owned navigation controls. */
public class CustomNaviActivity extends AppCompatActivity implements
        KNGuidance_GuideStateDelegate, KNGuidance_LocationGuideDelegate,
        KNGuidance_RouteGuideDelegate {
    private static final String TAG = "PleosCustomNavi";
    private static final String PLEOS_PERMISSION = "pleos.car.permission.FUSED_LOCATION";
    private static final int LOCATION_PERMISSION_REQUEST = 421;
    private final Handler main = new Handler(Looper.getMainLooper());
    private PleosNaviLocationBridge locationBridge;
    private TextView status;
    private TextView locationStatus;
    private Button start;
    private Button stop;
    private FrameLayout container;
    private KNMapView mapView;
    private KNRoute currentRoute;
    private KNGuide_Location lastLocation;
    private KNGuide_Route lastRouteGuide;
    private TextView maneuver;
    private TextView road;
    private TextView remaining;
    private Button follow;
    private Button overview;
    private boolean following = true;
    private KNGuidance guidance;
    private boolean active;
    private boolean pendingStart;
    private boolean busy;
    private int operation;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_custom_navi);
        status = findViewById(R.id.custom_navi_status);
        locationStatus = findViewById(R.id.custom_navi_location);
        start = findViewById(R.id.custom_navi_start);
        stop = findViewById(R.id.custom_navi_stop);
        container = findViewById(R.id.custom_navi_container);
        findViewById(R.id.custom_navi_back).setOnClickListener(v -> finish());
        start.setOnClickListener(v -> begin());
        stop.setOnClickListener(v -> {
            stopGuide();
            showStatus("안내를 종료했습니다.");
        });
        maneuver = findViewById(R.id.custom_navi_maneuver);
        road = findViewById(R.id.custom_navi_road);
        remaining = findViewById(R.id.custom_navi_remaining);
        follow = findViewById(R.id.custom_navi_follow);
        overview = findViewById(R.id.custom_navi_overview);
        follow.setOnClickListener(v -> {
            following = !following;
            follow.setText(following ? "위치 추적 켜짐" : "위치 추적 꺼짐");
            if (following && lastLocation != null) updateLocation(lastLocation);
        });
        overview.setOnClickListener(v -> showOverview());
        ((MapApplication) getApplication()).installNavigationSdk();
        locationBridge = new PleosNaviLocationBridge(this, new PleosNaviLocationBridge.Callback() {
            @Override public void onLocation(LocationData fix, long count) {
                locationStatus.setText(String.format(Locale.US,
                        "Pleos GPS %d회 · %.6f, %.6f · 방향 %.1f° · 목적지: 튜토리얼 좌표",
                        count, fix.getLatitude(), fix.getLongitude(), fix.getHeading()));
                if (((MapApplication) getApplication()).isNavigationAuthenticated()) {
                    locationBridge.feed(KNSDK.INSTANCE.sharedGpsManager());
                }
                if (pendingStart && !busy) authenticateAndRoute();
            }

            @Override public void onLocationError(String message) {
                locationStatus.setText(message);
            }
        });
    }

    @Override protected void onStart() {
        super.onStart();
        active = true;
        if (hasLocationPermissions()) locationBridge.start();
    }

    private boolean hasLocationPermissions() {
        return checkSelfPermission(PLEOS_PERMISSION) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void begin() {
        if (busy || guidance != null) return;
        if (BuildConfig.KAKAO_NATIVE_APP_KEY.equals("your_app_key")
                || BuildConfig.KAKAO_NATIVE_APP_KEY.trim().isEmpty()) {
            showStatus("local.properties에 kakao.nativeAppKey를 설정해 주세요.");
            return;
        }
        pendingStart = true;
        if (!hasLocationPermissions()) {
            List<String> missing = new ArrayList<>();
            for (String permission : new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION, PLEOS_PERMISSION}) {
                if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) missing.add(permission);
            }
            ActivityCompat.requestPermissions(this, missing.toArray(new String[0]), LOCATION_PERMISSION_REQUEST);
            return;
        }
        locationBridge.start();
        if (locationBridge.getFreshLocation() != null) authenticateAndRoute();
        else {
            start.setEnabled(false);
            stop.setEnabled(true);
            showStatus("Pleos GPS 위치를 기다리고 있습니다.");
            final int waitingOperation = operation;
            main.postDelayed(() -> {
                if (active && waitingOperation == operation && pendingStart && !busy) {
                    pendingStart = false;
                    start.setEnabled(true);
                    stop.setEnabled(false);
                    showStatus("GPS 위치를 받지 못했습니다. 위치 설정을 확인한 뒤 다시 시도해 주세요.");
                }
            }, 15_000);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                                     @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != LOCATION_PERMISSION_REQUEST || !active) return;
        if (hasLocationPermissions()) begin();
        else {
            pendingStart = false;
            showStatus("정확한 위치와 Pleos 차량 위치 권한이 필요합니다.");
        }
    }

    private void authenticateAndRoute() {
        if (!active || busy || locationBridge.getFreshLocation() == null) return;
        pendingStart = false;
        busy = true;
        start.setEnabled(false);
        stop.setEnabled(true);
        final int request = ++operation;
        MapApplication app = (MapApplication) getApplication();
        if (app.isNavigationAuthenticated()) {
            requestRoute(request);
            return;
        }
        showStatus("카카오내비 SDK 인증 중…");
        String userId = getPreferences(MODE_PRIVATE).getString("naviUserId", null);
        if (userId == null) {
            userId = UUID.randomUUID().toString();
            getPreferences(MODE_PRIVATE).edit().putString("naviUserId", userId).apply();
        }
        KNSDK.INSTANCE.initializeWithAppKey(BuildConfig.KAKAO_NATIVE_APP_KEY, BuildConfig.VERSION_NAME,
                "pleos-tutorial", userId, KNLanguageType.KNLanguageType_KOREAN, error -> {
                    runOnUiThread(() -> {
                        app.setNavigationAuthenticated(error == null);
                        if (!isCurrent(request)) return;
                        if (error != null) fail("SDK 인증", error);
                        else requestRoute(request);
                    });
                    return Unit.INSTANCE;
                });
    }

    private boolean isCurrent(int request) {
        return active && request == operation && !isFinishing() && !isDestroyed();
    }

    private void requestRoute(int request) {
        LocationData fix = locationBridge.getFreshLocation();
        if (fix == null) {
            fail("경로 요청 전 GPS 위치가 오래되었습니다. 다시 시도해 주세요.");
            return;
        }
        locationBridge.feed(KNSDK.INSTANCE.sharedGpsManager());
        DoublePoint point = KNSDK.INSTANCE.convertWGS84ToKATEC(fix.getLongitude(), fix.getLatitude());
        KNPOI origin = new KNPOI("Pleos 현재 위치",
                new IntPoint((int) Math.round(point.getX()), (int) Math.round(point.getY())));
        // Destination from the official and_01 tutorial, expressed in KATEC coordinates.
        KNPOI destination = new KNPOI("튜토리얼 목적지", new IntPoint(321497, 532896));
        showStatus("Pleos 현재 위치에서 경로 생성 중…");
        KNSDK.INSTANCE.makeTripWithStart(origin, destination, null, "pleos-tutorial", (error, trip) -> {
            runOnUiThread(() -> {
                if (!isCurrent(request)) return;
                if (error != null) fail("경로 생성", error);
                else if (trip == null) fail("경로 데이터가 없습니다.");
                else routeTrip(trip, request);
            });
            return Unit.INSTANCE;
        });
    }

    private void routeTrip(KNTrip trip, int request) {
        showStatus("목적지까지 경로 탐색 중…");
        trip.routeWithPriority(KNRoutePriority.KNRoutePriority_Recommand, 0, (error, routes) -> {
            runOnUiThread(() -> {
                if (!isCurrent(request)) return;
                if (error != null) fail("경로 탐색", error);
                else if (routes == null || routes.isEmpty()) fail("안내 가능한 경로가 없습니다.");
                else startGuide(trip, routes.get(0), request);
            });
            return Unit.INSTANCE;
        });
    }

    private void startGuide(KNTrip trip, KNRoute route, int request) {
        showStatus("길안내 지도 준비 중…");
        final KNMapView view = new KNMapView(this);
        mapView = view;
        container.addView(view, new FrameLayout.LayoutParams(-1, -1));
        KNSDK.INSTANCE.handleWillEnterForeground();
        KNSDK.INSTANCE.handleDidBecomeActive();
        KNSDK.INSTANCE.bindingMapView(view, KNMapTheme.Companion.driveDay(), error -> {
            runOnUiThread(() -> {
                if (!isCurrent(request) || mapView != view) return;
                if (error != null) {
                    fail("지도 초기화", error);
                    return;
                }
                currentRoute = route;
                view.setRoute(route);
                view.setUsePanningGesture(true);
                view.setUseZoomGesture(true);
                guidance = KNSDK.INSTANCE.sharedGuidance();
                if (guidance == null) {
                    fail("길안내 객체를 만들지 못했습니다.");
                    return;
                }
                guidance.setGuideStateDelegate(this);
                guidance.setLocationGuideDelegate(this);
                guidance.setRouteGuideDelegate(this);
                following = true;
                follow.setText("위치 추적 켜짐");
                follow.setEnabled(true);
                overview.setEnabled(true);
                updateRemaining(route.getTotalDist(), route.getTotalTime());
                maneuver.setText("경로에 진입해 주세요");
                locationBridge.feed(KNSDK.INSTANCE.sharedGpsManager());
                // No KNNaviView: the application starts the engine and consumes its callbacks.
                guidance.startWithTrip(trip, KNRoutePriority.KNRoutePriority_Recommand, 0);
                busy = false;
                showStatus("직접 구성한 화면으로 길안내 중 · Pleos GPS");
                Log.i(TAG, "Map bound; core guidance started");
            });
            return Unit.INSTANCE;
        });
    }

    private void updateLocation(KNGuide_Location update) {
        lastLocation = update;
        KNMapView view = mapView;
        if (view == null) return;
        KNGPSData gps = update.getGpsMatched();
        if (gps == null) gps = update.getGpsOrigin();
        if (gps != null) {
            FloatPoint point = new FloatPoint((float) gps.getPos().getX(), (float) gps.getPos().getY());
            view.setGpsOrigin(update.getGpsOrigin());
            view.setGpsMatched(update.getGpsMatched());
            if (view.getUserLocation() != null) {
                view.getUserLocation().setVisible(true);
                view.getUserLocation().animate(point, gps.getAngle(), 500L, false);
            }
            if (following) {
                // A fixed sample camera scale; route engine coordinates are KATEC.
                view.moveCamera(new KNMapCameraUpdate().targetTo(point).zoomTo(3f)
                        .bearingTo(gps.getAngle()).tiltTo(0f), false, false);
            }
        }
        KNLocation location = update.getLocationForPrimaryRoute();
        if (location != null && location.getRoute() != null) {
            KNRoute route = location.getRoute();
            if (currentRoute != route) {
                currentRoute = route;
                view.setRoute(route);
            }
            view.cullPassedRoute(location, false);
            updateRemaining(route.remainDistFromLocation(location), route.remainTimeFromLocation(location));
            String roadName = location.getRoadName();
            road.setText(roadName == null || roadName.isEmpty() ? "현재 도로 확인 중" : roadName);
        }
        updateManeuver();
    }

    private void updateManeuver() {
        KNDirection direction = lastRouteGuide == null ? null : lastRouteGuide.getCurDirection();
        if (direction != null && direction.getRgCode() == KNRGCode.KNRGCode_Start
                && lastRouteGuide.getNextDirection() != null) {
            direction = lastRouteGuide.getNextDirection();
        }
        if (direction == null) return;
        KNLocation current = lastLocation == null ? null : lastLocation.getLocationForPrimaryRoute();
        KNLocation target = direction.getLocation();
        String distance = "";
        if (current != null && target != null && current.getRoute() == target.getRoute()) {
            distance = formatDistance(Math.max(0, current.distToLocation(target))) + " 후 ";
        }
        String names = direction.getDirectionNames() == null ? "" : android.text.TextUtils.join(" · ", direction.getDirectionNames());
        if (names.isEmpty() && direction.getNodeName() != null) names = direction.getNodeName();
        maneuver.setText(distance + instruction(direction.getRgCode())
                + (names.isEmpty() ? "" : "\n" + names));
    }

    private static String instruction(KNRGCode code) {
        if (code == KNRGCode.KNRGCode_Start) return "출발";
        if (code == KNRGCode.KNRGCode_Via) return "경유지";
        if (code == KNRGCode.KNRGCode_Goal) return "목적지 도착";
        if (code == KNRGCode.KNRGCode_UTurn) return "↶ 유턴";
        if (code == KNRGCode.KNRGCode_LeftTurn) return "↰ 좌회전";
        if (code == KNRGCode.KNRGCode_UnprotectedLeftTurn) return "↰ 비보호 좌회전";
        if (code == KNRGCode.KNRGCode_RightTurn) return "↱ 우회전";
        if (code == KNRGCode.KNRGCode_Straight) return "↑ 직진";
        if (code == null) return "경로를 따라 주행";
        // Other codes retain their exact SDK label in this minimal sample.
        return "경로 안내 · " + code.name().replace("KNRGCode_", "");
    }

    private void updateRemaining(int distance, int seconds) {
        int safeSeconds = Math.max(0, seconds);
        String arrival = new SimpleDateFormat("HH:mm", Locale.KOREA)
                .format(new Date(System.currentTimeMillis() + safeSeconds * 1000L));
        remaining.setText(formatDistance(distance) + " 남음  ·  " + ((safeSeconds + 59) / 60)
                + "분  ·  " + arrival + " 도착 예정");
    }

    private static String formatDistance(int meters) {
        return meters >= 1000 ? String.format(Locale.KOREA, "%.1f km", meters / 1000.0)
                : Math.max(0, meters) + " m";
    }

    private void showOverview() {
        if (mapView == null || currentRoute == null || mapView.getWidth() == 0 || mapView.getHeight() == 0) return;
        following = false;
        follow.setText("위치 추적 꺼짐");
        float padding = 24 * getResources().getDisplayMetrics().density;
        float top = Math.min(mapView.getHeight() * .35f, maneuver.getHeight() + road.getHeight() + padding * 3);
        // fitTo takes a screen rectangle in pixels, rather than four padding values.
        RectF visibleArea = new RectF(padding, top, mapView.getWidth() - padding, mapView.getHeight() - padding);
        mapView.moveCamera(new KNMapCameraUpdate().fitTo(new KNMapCoordinateRegion()
                .initWithRoute(Collections.singletonList(currentRoute)), visibleArea)
                .bearingTo(0f).tiltTo(0f), false, false);
    }

    private void fail(String stage, KNError error) {
        fail(stage + " 실패 (" + error.getCode() + "): " + error.getMsg());
    }

    private void fail(String message) {
        stopGuide();
        showStatus(message);
    }

    private void showStatus(String message) {
        status.setText(message);
        Log.i(TAG, message);
    }

    private void stopGuide() {
        ++operation;
        pendingStart = false;
        busy = false;
        if (guidance != null) {
            guidance.setGuideStateDelegate(null);
            guidance.setLocationGuideDelegate(null);
            guidance.setRouteGuideDelegate(null);
            guidance.stop();
            guidance = null;
        }
        if (mapView != null) {
            // Detachment disposes the SDK renderer and GL surface.
            container.removeView(mapView);
            mapView = null;
        }
        currentRoute = null;
        lastLocation = null;
        lastRouteGuide = null;
        maneuver.setText("안내를 시작해 주세요");
        road.setText("현재 도로");
        remaining.setText("목적지: 공식 튜토리얼 좌표");
        start.setEnabled(true);
        stop.setEnabled(false);
        follow.setEnabled(false);
        overview.setEnabled(false);
    }

    @Override protected void onStop() {
        boolean wasNavigating = busy || pendingStart || guidance != null;
        active = false;
        main.removeCallbacksAndMessages(null);
        stopGuide();
        if (wasNavigating) showStatus("화면을 나가 안내를 종료했습니다. 다시 시작해 주세요.");
        locationBridge.stop();
        if (((MapApplication) getApplication()).isNavigationAuthenticated()) {
            KNSDK.INSTANCE.handleDidEnterBackground();
        }
        super.onStop();
    }

    private void onGuide(KNGuidance source, Runnable update) {
        final int request = operation;
        runOnUiThread(() -> {
            if (isCurrent(request) && guidance == source) update.run();
        });
    }

    @Override public void guidanceGuideStarted(KNGuidance value) {
        onGuide(value, () -> showStatus("직접 구성한 화면으로 길안내 중 · Pleos GPS"));
    }
    @Override public void guidanceCheckingRouteChange(KNGuidance value) {
        onGuide(value, () -> showStatus("경로 변경 확인 중…"));
    }
    @Override public void guidanceRouteUnchanged(KNGuidance value) {
        onGuide(value, () -> showStatus("기존 경로로 안내 중"));
    }
    @Override public void guidanceRouteUnchangedWithError(KNGuidance value, KNError error) {
        onGuide(value, () -> showStatus("경로 갱신 실패 (" + error.getCode() + ") · 기존 경로 유지"));
    }
    @Override public void guidanceOutOfRoute(KNGuidance value) {
        onGuide(value, () -> showStatus("경로 이탈 · 새 경로 탐색 중…"));
    }
    @Override public void guidanceRouteChanged(KNGuidance value, KNRoute oldRoute, KNLocation oldLocation,
            KNRoute newRoute, KNLocation newLocation, KNGuideRouteChangeReason reason) {
        onGuide(value, () -> {
            currentRoute = newRoute;
            lastRouteGuide = null;
            lastLocation = null;
            maneuver.setText("새 경로로 안내 중");
            if (mapView != null && newRoute != null) {
                mapView.setRoute(newRoute);
                updateRemaining(newRoute.getTotalDist(), newRoute.getTotalTime());
            }
            showStatus("경로 변경 반영 완료");
        });
    }
    @Override public void guidanceGuideEnded(KNGuidance value) {
        onGuide(value, () -> {
            stopGuide();
            showStatus("길안내가 종료되었습니다.");
        });
    }
    @Override public void guidanceDidUpdateRoutes(KNGuidance value, List<KNRoute> routes, KNMultiRouteInfo info) {
        onGuide(value, () -> {
            if (mapView != null && routes != null && !routes.isEmpty()) {
                currentRoute = routes.get(0);
                mapView.setRoute(currentRoute);
            }
        });
    }
    @Override public void guidanceDidUpdateIndoorRoute(KNGuidance value, KNRoute route) {
        // Indoor navigation is outside the scope of this driving sample.
    }
    @Override public void guidanceDidUpdateLocation(KNGuidance value, KNGuide_Location location) {
        onGuide(value, () -> updateLocation(location));
    }
    @Override public void guidanceDidUpdateRouteGuide(KNGuidance value, KNGuide_Route route) {
        onGuide(value, () -> {
            lastRouteGuide = route;
            updateManeuver();
        });
    }
}
