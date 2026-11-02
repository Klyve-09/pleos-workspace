package com.kakao.maps.open.android.navigation;

import android.Manifest;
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
import com.kakaomobility.knsdk.KNRoutePriority;
import com.kakaomobility.knsdk.KNSDK;
import com.kakaomobility.knsdk.common.objects.KNError;
import com.kakaomobility.knsdk.common.objects.KNPOI;
import com.kakaomobility.knsdk.common.util.DoublePoint;
import com.kakaomobility.knsdk.common.util.IntPoint;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuidance;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuidance_CitsGuideDelegate;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuidance_GuideStateDelegate;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuidance_LocationGuideDelegate;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuidance_RouteGuideDelegate;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuidance_SafetyGuideDelegate;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuidance_VoiceGuideDelegate;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuideRouteChangeReason;
import com.kakaomobility.knsdk.guidance.knguidance.KNGuideState;
import com.kakaomobility.knsdk.guidance.knguidance.citsguide.KNGuide_Cits;
import com.kakaomobility.knsdk.guidance.knguidance.common.KNLocation;
import com.kakaomobility.knsdk.guidance.knguidance.locationguide.KNGuide_Location;
import com.kakaomobility.knsdk.guidance.knguidance.routeguide.KNGuide_Route;
import com.kakaomobility.knsdk.guidance.knguidance.routeguide.objects.KNMultiRouteInfo;
import com.kakaomobility.knsdk.guidance.knguidance.safetyguide.KNGuide_Safety;
import com.kakaomobility.knsdk.guidance.knguidance.safetyguide.objects.KNSafety;
import com.kakaomobility.knsdk.guidance.knguidance.voiceguide.KNGuide_Voice;
import com.kakaomobility.knsdk.trip.kntrip.KNTrip;
import com.kakaomobility.knsdk.trip.kntrip.knroute.KNRoute;
import com.kakaomobility.knsdk.ui.view.KNNaviView;
import com.kakaomobility.knsdk.ui.view.KNNaviView_GuideStateDelegate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import kotlin.Unit;

/** https://developers.kakaomobility.com/tutorials/and_01, adapted to SDK 1.12.8 and Pleos GPS. */
public class NaviTutorialActivity extends AppCompatActivity implements
        KNGuidance_GuideStateDelegate, KNGuidance_LocationGuideDelegate,
        KNGuidance_RouteGuideDelegate, KNGuidance_SafetyGuideDelegate,
        KNGuidance_VoiceGuideDelegate, KNGuidance_CitsGuideDelegate {
    private static final String TAG = "PleosNaviTutorial";
    private static final String PLEOS_PERMISSION = "pleos.car.permission.FUSED_LOCATION";
    private static final int LOCATION_PERMISSION_REQUEST = 421;
    private final Handler main = new Handler(Looper.getMainLooper());
    private PleosNaviLocationBridge locationBridge;
    private TextView status;
    private TextView locationStatus;
    private Button start;
    private Button stop;
    private FrameLayout container;
    private KNNaviView naviView;
    private KNGuidance guidance;
    private boolean active;
    private boolean pendingStart;
    private boolean busy;
    private int operation;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_navi_tutorial);
        status = findViewById(R.id.navi_status);
        locationStatus = findViewById(R.id.navi_location);
        start = findViewById(R.id.navi_start);
        stop = findViewById(R.id.navi_stop);
        container = findViewById(R.id.navi_container);
        findViewById(R.id.navi_back).setOnClickListener(v -> finish());
        start.setOnClickListener(v -> begin());
        stop.setOnClickListener(v -> {
            stopGuide();
            showStatus("안내를 종료했습니다.");
        });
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
                else startGuide(trip);
            });
            return Unit.INSTANCE;
        });
    }

    private void startGuide(KNTrip trip) {
        guidance = KNSDK.INSTANCE.sharedGuidance();
        if (guidance == null) {
            fail("길안내 객체를 만들지 못했습니다.");
            return;
        }
        naviView = (KNNaviView) getLayoutInflater().inflate(R.layout.view_navi_tutorial, container, false);
        container.addView(naviView);
        final KNNaviView currentView = naviView;
        naviView.setGuideStateDelegate(new KNNaviView_GuideStateDelegate() {
            @Override public void naviViewGuideState(KNGuideState state) {
                Log.d(TAG, "Guide state: " + state);
            }

            @Override public void naviViewGuideEnded() {
                main.post(() -> {
                    if (active && naviView == currentView) {
                        stopGuide();
                        showStatus("안내를 종료했습니다.");
                    }
                });
            }
        });
        guidance.setGuideStateDelegate(this);
        guidance.setLocationGuideDelegate(this);
        guidance.setRouteGuideDelegate(this);
        guidance.setSafetyGuideDelegate(this);
        guidance.setVoiceGuideDelegate(this);
        guidance.setCitsGuideDelegate(this);
        KNSDK.INSTANCE.handleWillEnterForeground();
        KNSDK.INSTANCE.handleDidBecomeActive();
        locationBridge.feed(KNSDK.INSTANCE.sharedGpsManager());
        naviView.initWithGuidance(guidance, trip, KNRoutePriority.KNRoutePriority_Recommand, 0);
        busy = false;
        showStatus("길안내 시작 · 위치 입력: Pleos FusedLocation");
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
            guidance.setSafetyGuideDelegate(null);
            guidance.setVoiceGuideDelegate(null);
            guidance.setCitsGuideDelegate(null);
            guidance.stop();
            guidance = null;
        }
        container.removeAllViews();
        naviView = null;
        start.setEnabled(true);
        stop.setEnabled(false);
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

    private void updateView(java.util.function.Consumer<KNNaviView> callback) {
        runOnUiThread(() -> {
            if (active && naviView != null) callback.accept(naviView);
        });
    }

    @Override public void guidanceGuideStarted(KNGuidance value) {
        updateView(view -> view.guidanceGuideStarted(value));
    }
    @Override public void guidanceCheckingRouteChange(KNGuidance value) {
        updateView(view -> view.guidanceCheckingRouteChange(value));
    }
    @Override public void guidanceRouteUnchanged(KNGuidance value) {
        updateView(view -> view.guidanceRouteUnchanged(value));
    }
    @Override public void guidanceRouteUnchangedWithError(KNGuidance value, KNError error) {
        updateView(view -> view.guidanceRouteUnchangedWithError(value, error));
    }
    @Override public void guidanceOutOfRoute(KNGuidance value) {
        updateView(view -> view.guidanceOutOfRoute(value));
    }
    @Override public void guidanceRouteChanged(KNGuidance value, KNRoute oldRoute, KNLocation oldLocation,
            KNRoute newRoute, KNLocation newLocation, KNGuideRouteChangeReason reason) {
        updateView(view -> view.guidanceRouteChanged(value));
    }
    @Override public void guidanceGuideEnded(KNGuidance value) {
        updateView(view -> view.guidanceGuideEnded(value, true));
    }
    @Override public void guidanceDidUpdateRoutes(KNGuidance value, List<KNRoute> routes, KNMultiRouteInfo info) {
        updateView(view -> view.guidanceDidUpdateRoutes(value, routes, info));
    }
    @Override public void guidanceDidUpdateIndoorRoute(KNGuidance value, KNRoute route) {
        updateView(view -> view.guidanceDidUpdateIndoorRoute(value, route));
    }
    @Override public void guidanceDidUpdateLocation(KNGuidance value, KNGuide_Location location) {
        updateView(view -> view.guidanceDidUpdateLocation(value, location));
    }
    @Override public void guidanceDidUpdateRouteGuide(KNGuidance value, KNGuide_Route route) {
        updateView(view -> view.guidanceDidUpdateRouteGuide(value, route));
    }
    @Override public void guidanceDidUpdateSafetyGuide(KNGuidance value, KNGuide_Safety safety) {
        updateView(view -> view.guidanceDidUpdateSafetyGuide(value, safety));
    }
    @Override public void guidanceDidUpdateAroundSafeties(KNGuidance value, List<? extends KNSafety> safeties) {
        updateView(view -> view.guidanceDidUpdateAroundSafeties(value, safeties));
    }
    @Override public boolean shouldPlayVoiceGuide(KNGuidance value, KNGuide_Voice voice, List<byte[]> data) {
        return naviView != null && naviView.shouldPlayVoiceGuide(value, voice, data);
    }
    @Override public void willPlayVoiceGuide(KNGuidance value, KNGuide_Voice voice) {
        updateView(view -> view.willPlayVoiceGuide(value, voice));
    }
    @Override public void didFinishPlayVoiceGuide(KNGuidance value, KNGuide_Voice voice) {
        updateView(view -> view.didFinishPlayVoiceGuide(value, voice));
    }
    @Override public void didUpdateCitsGuide(KNGuidance value, KNGuide_Cits cits) {
        updateView(view -> view.didUpdateCitsGuide(value, cits));
    }
}
