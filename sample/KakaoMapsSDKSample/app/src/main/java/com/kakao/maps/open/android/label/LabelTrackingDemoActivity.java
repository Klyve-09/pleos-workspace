package com.kakao.maps.open.android.label;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.view.View;
import android.widget.RadioButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.DeviceOrientation;
import com.google.android.gms.location.DeviceOrientationListener;
import com.google.android.gms.location.DeviceOrientationRequest;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.FusedOrientationProviderClient;
import com.google.android.gms.location.LocationListener;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationServices;
import com.kakao.maps.open.android.R;
import com.kakao.vectormap.KakaoMap;
import com.kakao.vectormap.KakaoMapReadyCallback;
import com.kakao.vectormap.LatLng;
import com.kakao.vectormap.MapLifeCycleCallback;
import com.kakao.vectormap.MapView;
import com.kakao.vectormap.animation.Interpolation;
import com.kakao.vectormap.camera.CameraUpdateFactory;
import com.kakao.vectormap.label.Label;
import com.kakao.vectormap.label.LabelLayer;
import com.kakao.vectormap.label.LabelOptions;
import com.kakao.vectormap.label.LabelStyle;
import com.kakao.vectormap.label.LabelStyles;
import com.kakao.vectormap.label.TrackingManager;
import com.kakao.vectormap.label.TransformMethod;
import com.kakao.vectormap.shape.DotPoints;
import com.kakao.vectormap.shape.Polygon;
import com.kakao.vectormap.shape.PolygonOptions;
import com.kakao.vectormap.shape.PolygonStyles;
import com.kakao.vectormap.shape.PolygonStylesSet;
import com.kakao.vectormap.shape.ShapeAnimator;
import com.kakao.vectormap.shape.animation.CircleWave;
import com.kakao.vectormap.shape.animation.CircleWaves;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LabelTrackingDemoActivity extends AppCompatActivity {

    private final int PERMISSIONS_REQUEST_CODE = 100;

    String[] permissions = new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION};

    private FusedOrientationProviderClient orientationProviderClient;
    private FusedLocationProviderClient locationProviderClient;
    private Label locationLabel, headingLabel;
    private KakaoMap kakaoMap;
    private Polygon circleWavePolygon;

    private TrackingManager trackingManager;
    private Location lastLocation;

    LocationListener locationListener = new LocationListener() {
        @Override
        public void onLocationChanged(@NonNull Location location) {
            lastLocation = location;

            // 위치가 업데이트 될 때마다 Label 의 위치를 업데이트 시킨다.
            if (locationLabel != null) {
                locationLabel.moveTo(LatLng.from(lastLocation.getLatitude(),
                        lastLocation.getLongitude()));
            }
        }
    };

    DeviceOrientationListener orientationListener = new DeviceOrientationListener() {
        @Override
        public void onDeviceOrientationChanged(@NonNull DeviceOrientation orientation) {

            // 방향이 업데이트 될 때마다 Label 의 방향을 업데이트 시킨다.
            if (headingLabel != null) {
                headingLabel.rotateTo((float) Math.toRadians(orientation.getHeadingDegrees()));
            }
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_label_tracking);
        setTitle("Label Tracking Demo");

        orientationProviderClient = LocationServices.getFusedOrientationProviderClient(this);
        locationProviderClient = LocationServices.getFusedLocationProviderClient(this);

        MapView mapView = findViewById(R.id.map_view);
        mapView.start(new MapLifeCycleCallback() {
            @Override
            public void onMapDestroy() {

            }

            @Override
            public void onMapError(Exception e) {

            }
        }, new KakaoMapReadyCallback() {
            @Override
            public void onMapReady(@NonNull KakaoMap map) {
                kakaoMap = map;
                kakaoMap.getCompass().show();

                trackingManager = kakaoMap.getTrackingManager();

                LatLng position = (lastLocation == null)
                        ? kakaoMap.getCameraPosition().getPosition()
                        : LatLng.from(lastLocation.getLatitude(), lastLocation.getLongitude());

                // 지도의 현재 위치를 바꾼다.
                kakaoMap.moveCamera(CameraUpdateFactory.newCenterPosition(position));

                // 현재 위치를 표시 할 Label 을 생성한다.
                LabelLayer labelLayer = kakaoMap.getLabelManager().getLayer();
                locationLabel = labelLayer.addLabel(LabelOptions.from(position).setRank(10)
                        .setStyles(LabelStyles.from(LabelStyle.from(R.drawable.current_location)
                                .setAnchorPoint(0.5f, 0.5f)))
                        .setTransform(TransformMethod.AbsoluteRotation_Decal));

                // 방향을 표시 할 Label 을 생성한다.
                // rank 로 locationLabel 보다 낮은 값을 주어서 headingLabel 이 locationLabel 보다 뒤에 그려지도록 한다.
                headingLabel = labelLayer.addLabel(LabelOptions.from(position).setRank(9)
                        .setStyles(LabelStyles.from(LabelStyle.from(R.drawable.red_direction_area)
                                .setAnchorPoint(0.5f, 1.0f)))
                        .setTransform(TransformMethod.AbsoluteRotation_Decal));

                // headingLabel 이 locationLabel 과 함께 움직이도록 설정한다.
                locationLabel.addSharePosition(headingLabel);

                // circle wave 를 위한 반지름 1 짜리 Polygon 을 생성한다.
                circleWavePolygon = kakaoMap.getShapeManager().getLayer().addPolygon(
                        PolygonOptions.from("circlePolygon")
                                .setVisible(false)
                                .setDotPoints(DotPoints.fromCircle(position, 1.0f))
                                .setStylesSet(PolygonStylesSet.from(
                                        PolygonStyles.from(Color.parseColor("#f55d44")))));

                // circleWavePolygon 이 현재 위치 Label 의 transform 에 따라 움직이도록 설정한다.
                locationLabel.addShareTransform(circleWavePolygon);

            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();

        checkPermissions();

        ExecutorService executor = Executors.newSingleThreadExecutor();
        DeviceOrientationRequest request = new DeviceOrientationRequest
                .Builder(DeviceOrientationRequest.OUTPUT_PERIOD_DEFAULT).build();
        orientationProviderClient.requestOrientationUpdates(request, executor, orientationListener);

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {

            LocationRequest locationRequest = new LocationRequest.Builder(1000).build();
            locationProviderClient.requestLocationUpdates(locationRequest, executor, locationListener);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();

        orientationProviderClient.removeOrientationUpdates(orientationListener);
        locationProviderClient.removeLocationUpdates(locationListener);
    }

    public void onButtonClicked(View view) {
        getCircleWaveAnimator().stop();

        circleWavePolygon.show();
        circleWavePolygon.setPosition(locationLabel.getPosition());

        // 항상 animator 시작 전에 Polygon 을 추가해야 한다.
        getCircleWaveAnimator().addPolygons(circleWavePolygon);
        getCircleWaveAnimator().start();
    }

    public void onCheckBoxClicked(View view) {
        boolean isChecked = ((RadioButton) view).isChecked();

        switch (view.getId()) {
            case R.id.ck_stop_tracking:
                trackingManager.stopTracking();
                break;

            case R.id.ck_tracking_heading:
                if (isChecked) {
                    trackingManager.stopTracking();
                    // 현위치마커의 heading 방향에 따라 지도도 같이 따라 움직이도록 설정한다.
                    // 즉, 현위치마커의 heading 은 항상 기기의 위쪽을 바라보도록 만든다.
                    trackingManager.setTrackingRotation(true);
                    trackingManager.startTracking(headingLabel);
                }
                break;

            case R.id.ck_tracking_location:
                if (isChecked) {
                    trackingManager.stopTracking();
                    // 현위치마커의 heading 방향과 상관없이 지도는 움직이지 않도록 설정한다.
                    trackingManager.setTrackingRotation(false);
                    trackingManager.startTracking(headingLabel);
                }
                break;
        }
    }

    private ShapeAnimator getCircleWaveAnimator() {
        ShapeAnimator shapeAnimator = kakaoMap.getShapeManager().getAnimator("circle_wave_anim");
        if (shapeAnimator == null) {
            CircleWaves circleWaves = CircleWaves.from("circle_wave_anim",
                            CircleWave.from(1, 0, 0, 120))
                    .setHideShapeAtStop(true)
                    .setInterpolation(Interpolation.CubicInOut)
                    .setDuration(1500)
                    .setRepeatCount(3);
            shapeAnimator = kakaoMap.getShapeManager().addAnimator(circleWaves);

            circleWavePolygon.show();
        }

        return shapeAnimator;
    }

    private void checkPermissions() {
        List<String> requestList = new ArrayList<>();
        for (String permission : permissions) {
            if (ActivityCompat.checkSelfPermission(this, permission)
                    != PackageManager.PERMISSION_GRANTED) {

                requestList.add(permission);
            }
        }

        if (!requestList.isEmpty()) {
            ActivityCompat.requestPermissions(this,
                    requestList.toArray(new String[requestList.size()]), PERMISSIONS_REQUEST_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == PERMISSIONS_REQUEST_CODE) {
            for (int grantResult : grantResults) {
                if (grantResult == PackageManager.PERMISSION_DENIED) {
                    Toast.makeText(LabelTrackingDemoActivity.this,
                            "위치 권한이 거부되었습니다.", Toast.LENGTH_SHORT).show();
                    return;
                }
            }
        }
    }
}
