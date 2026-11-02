package com.kakao.maps.open.android.camera;

import android.graphics.Color;
import android.graphics.PointF;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.kakao.maps.open.android.R;
import com.kakao.vectormap.GestureType;
import com.kakao.vectormap.KakaoMap;
import com.kakao.vectormap.KakaoMapReadyCallback;
import com.kakao.vectormap.LatLng;
import com.kakao.vectormap.LatLngBounds;
import com.kakao.vectormap.MapLifeCycleCallback;
import com.kakao.vectormap.MapView;
import com.kakao.vectormap.Poi;
import com.kakao.vectormap.camera.CameraAnimation;
import com.kakao.vectormap.camera.CameraPosition;
import com.kakao.vectormap.camera.CameraUpdateFactory;
import com.kakao.vectormap.label.Label;
import com.kakao.vectormap.label.LabelOptions;
import com.kakao.vectormap.shape.DotPoints;
import com.kakao.vectormap.shape.Polygon;
import com.kakao.vectormap.shape.PolygonOptions;
import com.kakao.vectormap.shape.PolygonStyle;
import com.kakao.vectormap.shape.PolygonStyles;
import com.kakao.vectormap.shape.PolygonStylesSet;
import com.kakao.vectormap.shape.ShapeLayer;
import com.kakao.vectormap.utils.MapUtils;

import java.util.ArrayList;
import java.util.List;

public class CameraFitPointsDemoActivity extends AppCompatActivity {
    private TextView tvZoomLevel;
    private KakaoMap kakaoMap;
    private ShapeLayer shapeLayer;
    private int padding = 100;
    private int maxZoomLevel = 13;
    private List<Label> selectedList = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_camera_fit_points_demo);

        setTitle("FitMapPoints Demo");

        tvZoomLevel = findViewById(R.id.tv_camera_state);
        ((TextView) findViewById(R.id.tv_padding)).setText(String.valueOf(padding));
        ((TextView) findViewById(R.id.tv_max_zoom_level)).setText(String.valueOf(maxZoomLevel));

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
            public void onMapReady(KakaoMap map) {
                kakaoMap = map;
                shapeLayer = kakaoMap.getShapeManager().getLayer();

                kakaoMap.setOnCameraMoveEndListener(new KakaoMap.OnCameraMoveEndListener() {
                    @Override
                    public void onCameraMoveEnd(@NonNull KakaoMap kakaoMap,
                                                @NonNull CameraPosition cameraPosition,
                                                @NonNull GestureType gestureType) {
                        tvZoomLevel.setText("ZoomLevel: " + cameraPosition.getZoomLevel());
                    }
                });

                kakaoMap.setOnMapClickListener(new KakaoMap.OnMapClickListener() {
                    @Override
                    public void onMapClicked(KakaoMap kakaoMap, LatLng position,
                                             PointF screenPoint, Poi poi) {

                        Label label = kakaoMap.getLabelManager().getLayer()
                                .addLabel(LabelOptions.from(position)
                                        .setStyles(R.drawable.red_dot_marker));
                        selectedList.add(label);
                    }
                });
            }
        });
    }

    public void onButtonClicked(View view) {
        switch (view.getId()) {
            case R.id.btn_can_fit:
                if (selectedList.isEmpty()) {
                    Toast.makeText(getApplicationContext(),
                            "지도에 클릭해서 좌표를 선택해주세요!", Toast.LENGTH_SHORT).show();
                    return;
                }

                boolean canShowPoints = kakaoMap.canShowMapPoints(maxZoomLevel, getSelectedPoints());
                Toast.makeText(getApplicationContext(),
                        "canShowMapPoints: " + canShowPoints, Toast.LENGTH_SHORT).show();
                break;
            case R.id.btn_fit_bounds:
                addCirclesAndFitBounds();
                break;
            case R.id.btn_fit:
                if (selectedList.isEmpty()) {
                    Toast.makeText(getApplicationContext(),
                            "지도에 클릭해서 좌표를 선택해주세요!", Toast.LENGTH_SHORT).show();
                    return;
                }

                kakaoMap.moveCamera(CameraUpdateFactory.fitMapPoints(getSelectedPoints(), padding),
                        CameraAnimation.from(500, true, true));
                break;
            case R.id.btn_clear:
                selectedList.clear();
                kakaoMap.getLabelManager().clearAll();
                break;
        }
    }

    private LatLng[] getSelectedPoints() {
        int count = selectedList.size();
        LatLng[] points = new LatLng[count];
        for (int i = 0; i < selectedList.size(); i++) {
            points[i] = selectedList.get(i).getPosition();
        }
        return points;
    }

    private void addCirclesAndFitBounds() {
        // circle1 의 스타일 설정
        PolygonStyles firstStyles = PolygonStyles.from(PolygonStyle.from(Color.argb(128, 0, 255, 0),
                1, Color.argb(128, 255, 0, 0)));

        // circle2 의 스타일 설정
        PolygonStyles secondStyles = PolygonStyles.from(PolygonStyle.from(Color.argb(128, 255, 255, 0),
                1, Color.argb(128, 255, 0, 0)));

        // circle1 과 circle2 의 중심점
        LatLng centerOfCircle1 = LatLng.from(37.537094, 127.005470);
        LatLng centerOfCircle2 = LatLng.from(37.551094, 127.019470);

        // circle1 과 circle2 의 반지름
        int radiusOfCircle1 = 500;
        int radiusOfCircle2 = 1000;

        // circle 추가
        Polygon circle1 = shapeLayer.addPolygon(PolygonOptions.from(
                        DotPoints.fromCircle(centerOfCircle1, radiusOfCircle1))
                .setStylesSet(PolygonStylesSet.from(firstStyles)).setTag(1234));

        Polygon circle2 = shapeLayer.addPolygon(PolygonOptions.from(
                        DotPoints.fromCircle(centerOfCircle2, radiusOfCircle2))
                .setStylesSet(PolygonStylesSet.from(secondStyles)).setTag(5678));

        // circle1 과 circle2 의 bounds 구하기
        LatLngBounds bounds1 = new LatLngBounds.Builder()
                .include(MapUtils.getEndPoint(centerOfCircle1, radiusOfCircle1, Math.toRadians(0)))
                .include(MapUtils.getEndPoint(centerOfCircle1, radiusOfCircle1, Math.toRadians(90)))
                .include(MapUtils.getEndPoint(centerOfCircle1, radiusOfCircle1, Math.toRadians(180)))
                .include(MapUtils.getEndPoint(centerOfCircle1, radiusOfCircle1, Math.toRadians(270)))
                .build();

        LatLngBounds bounds2 = new LatLngBounds.Builder()
                .include(MapUtils.getEndPoint(centerOfCircle2, radiusOfCircle2, Math.toRadians(0)))
                .include(MapUtils.getEndPoint(centerOfCircle2, radiusOfCircle2, Math.toRadians(90)))
                .include(MapUtils.getEndPoint(centerOfCircle2, radiusOfCircle2, Math.toRadians(180)))
                .include(MapUtils.getEndPoint(centerOfCircle2, radiusOfCircle2, Math.toRadians(270)))
                .build();

        LatLngBounds.Builder builder = new LatLngBounds.Builder();
        kakaoMap.moveCamera(CameraUpdateFactory.fitMapPoints(builder.include(bounds1.getNortheast())
                .include(bounds1.getSouthwest())
                .include(bounds2.getNortheast())
                .include(bounds2.getSouthwest())
                .build(), 50));
    }
}
