package com.kakao.maps.open.android.route;

import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.slider.LabelFormatter;
import com.google.android.material.slider.Slider;
import com.kakao.maps.open.android.R;
import com.kakao.vectormap.KakaoMap;
import com.kakao.vectormap.KakaoMapReadyCallback;
import com.kakao.vectormap.LatLng;
import com.kakao.vectormap.MapLifeCycleCallback;
import com.kakao.vectormap.MapLogger;
import com.kakao.vectormap.MapView;
import com.kakao.vectormap.animation.Interpolation;
import com.kakao.vectormap.route.OnRouteLineAnimatorStopCallback;
import com.kakao.vectormap.route.RouteLine;
import com.kakao.vectormap.route.RouteLineAnimator;
import com.kakao.vectormap.route.RouteLineLayer;
import com.kakao.vectormap.route.RouteLineManager;
import com.kakao.vectormap.route.RouteLineOptions;
import com.kakao.vectormap.route.RouteLineSegment;
import com.kakao.vectormap.route.RouteLineStyle;
import com.kakao.vectormap.route.animation.ProgressAnimation;
import com.kakao.vectormap.route.animation.ProgressDirection;
import com.kakao.vectormap.route.animation.ProgressType;

import java.util.List;

public class RouteLineProgressDemoActivity extends AppCompatActivity {

    private KakaoMap kakaoMap;
    private RouteLine routeLine;
    private Slider progressSlider;
    private RouteParseTask parseTask;
    private RouteLineManager routeLineManager;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_route_line_progress);
        setTitle("RouteLine Progress Demo");

        MapView mapView = findViewById(R.id.map_view);
        mapView.start(new MapLifeCycleCallback() {
            @Override
            public void onMapDestroy() {

            }

            @Override
            public void onMapError(Exception e) {

            }
        }, new KakaoMapReadyCallback() {

            @NonNull
            @Override
            public int getZoomLevel() {
                return 7;
            }

            @Override
            public void onMapReady(KakaoMap map) {
                kakaoMap = map;

                routeLineManager = kakaoMap.getRouteLineManager();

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

        progressSlider = findViewById(R.id.slider_progress);
        progressSlider.setLabelFormatter(new LabelFormatter() {
            @NonNull
            @Override
            public String getFormattedValue(float v) {
                v = (v - 100) * 0.01f;
                v = Math.round(v * 100) / 100.0f;

                routeLine.progressTo(v, 0);
                return String.valueOf(v);
            }
        });
    }

    public void onCheckBoxClicked(View view) {
        boolean isChecked = ((CheckBox) view).isChecked();

        switch (view.getId()) {
            case R.id.ck_progress_animation:
                if (isChecked) {
                    startProgressAnimation("progress_animation");
                } else {
                    routeLineManager.getAnimator("progress_animation").stop();
                }
                break;
        }
    }

    private void startProgressAnimation(String animatorId) {
        RouteLineAnimator animator = routeLineManager.getAnimator(animatorId);
        if (animator == null) {
            ProgressAnimation animation = ProgressAnimation.from(animatorId, 5000);
            animation.setInterpolation(Interpolation.Linear);
            animation.setProgressType(ProgressType.ToShow);
            animation.setProgressDirection(ProgressDirection.EndFirst);
            animation.setHideAtStop(false);
            animation.setResetToInitialState(true);
            animator = routeLineManager.addAnimator(animation);
        }

        animator.addRouteLines(routeLine);

        animator.start(new OnRouteLineAnimatorStopCallback() {
            @Override
            public void onRouteLineAnimatorStopped(RouteLineAnimator animator) {
                MapLogger.e("### RouteLine animator stopped: " + animator.getId());
            }
        });
    }
}
