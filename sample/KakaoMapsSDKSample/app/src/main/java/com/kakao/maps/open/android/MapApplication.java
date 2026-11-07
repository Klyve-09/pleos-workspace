package com.kakao.maps.open.android;

import android.app.Application;

import com.kakao.vectormap.KakaoMapSdk;


public class MapApplication extends Application {
    private boolean navigationAuthenticated;

    public synchronized void installNavigationSdk() {
        dev.klyves.pleos.kakaonavi.KakaoNavigator.install(this);
    }

    public boolean isNavigationAuthenticated() {
        return navigationAuthenticated;
    }

    public void setNavigationAuthenticated(boolean authenticated) {
        navigationAuthenticated = authenticated;
    }

    @Override
    public void onCreate() {
        super.onCreate();

        // https://apis.map.kakao.com/android_v2/docs/getting-started/quickstart/#2-%EB%84%A4%EC%9D%B4%ED%8B%B0%EB%B8%8C-%EC%95%B1-%ED%82%A4-%EC%B6%94%EA%B0%80
        KakaoMapSdk.init(this, BuildConfig.KAKAO_NATIVE_APP_KEY);
    }
}
