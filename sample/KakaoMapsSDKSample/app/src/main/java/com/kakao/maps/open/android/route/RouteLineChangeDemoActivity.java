package com.kakao.maps.open.android.route;


import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.kakao.maps.open.android.R;
import com.kakao.vectormap.GestureType;
import com.kakao.vectormap.KakaoMap;
import com.kakao.vectormap.KakaoMapReadyCallback;
import com.kakao.vectormap.LatLng;
import com.kakao.vectormap.MapLifeCycleCallback;
import com.kakao.vectormap.MapView;
import com.kakao.vectormap.camera.CameraPosition;
import com.kakao.vectormap.route.RouteLine;
import com.kakao.vectormap.route.RouteLineLayer;
import com.kakao.vectormap.route.RouteLineOptions;
import com.kakao.vectormap.route.RouteLineSegment;
import com.kakao.vectormap.route.RouteLineStyle;

import java.util.List;


public class RouteLineChangeDemoActivity extends AppCompatActivity {

    private KakaoMap kakaoMap;
    private RouteLine routeLine;
    private RouteParseTask parseTask;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_route_line_change);
        setTitle("RouteLine Change Demo");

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
            public int getZoomLevel() {
                return 7;
            }

            @Override
            public void onMapReady(KakaoMap map) {

                kakaoMap = map;
                kakaoMap.setOnCameraMoveEndListener(new KakaoMap.OnCameraMoveEndListener() {
                    @Override
                    public void onCameraMoveEnd(KakaoMap kakaoMap, CameraPosition cameraPosition,
                                                GestureType gestureType) {
                        ((TextView) findViewById(R.id.tv_camera_state))
                                .setText("Current ZoomLevel: " + cameraPosition.getZoomLevel());
                    }
                });

                parseTask = new RouteParseTask();
                parseTask.execute(new RouteParseTask.OnPointsParseCallback() {
                    @Override
                    public void onPointsParsed(List<List<LatLng>> result) {
                        RouteLineStyle style = RouteLineStyle.from(getBaseContext(),
                                R.style.SimpleRouteLineStyle);

                        RouteLineSegment[] segments = new RouteLineSegment[8];
                        for (int i = 0; i < segments.length; i++) {
                            segments[i] = RouteLineSegment.from(result.get(i), style);
                        }

                        RouteLineLayer layer = kakaoMap.getRouteLineManager().getLayer();
                        routeLine = layer.addRouteLine(RouteLineOptions.from(segments));
                    }
                });
            }
        });
    }

    public void onCheckBoxClicked(View view) {
        boolean isChecked = ((CheckBox) view).isChecked();

        switch (view.getId()) {
            case R.id.ck_change_style_all:
                if (isChecked) {
                    routeLine.changeStyle(RouteLineStyle.from(getBaseContext(),
                            R.style.BlueRouteArrowLineStyle));
                } else {
                    routeLine.changeStyle(RouteLineStyle.from(getBaseContext(),
                            R.style.SimpleRouteLineStyle));
                }
                break;
            case R.id.ck_change_segments:
                if (isChecked) {
                    RouteLineStyle style1 = RouteLineStyle.from(getBaseContext(),
                            R.style.RedRouteLineStyle);
                    RouteLineStyle style2 = RouteLineStyle.from(getBaseContext(),
                            R.style.BlueRouteArrowLineStyle);

                    List<RouteLineSegment> segments = routeLine.getSegments();
                    segments.get(0).setStyles(style1);
                    segments.get(1).setStyles(style2);
                    segments.get(2).setStyles(style2);
                    segments.get(3).setStyles(style2);
                    segments.get(5).setStyles(style2);
                    routeLine.changeSegments(segments);
                } else {
                    RouteLineStyle style = RouteLineStyle.from(getBaseContext(),
                            R.style.SimpleRouteLineStyle);

                    List<RouteLineSegment> segments = routeLine.getSegments();
                    segments.get(0).setStyles(style);
                    segments.get(1).setStyles(style);
                    segments.get(2).setStyles(style);
                    segments.get(3).setStyles(style);
                    segments.get(5).setStyles(style);
                    routeLine.changeSegments(segments);
                }
                break;
        }
    }
}
