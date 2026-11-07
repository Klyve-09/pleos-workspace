package com.kakao.maps.open.android.navigation;

import android.content.Context;
import ai.pleos.playground.location.fused.model.LocationData;
import com.kakaomobility.knsdk.common.gps.KNGPSManager;
import dev.klyves.pleos.location.LocationFix;
import dev.klyves.pleos.location.LocationState;
import dev.klyves.pleos.location.PleosLocationClient;
import dev.klyves.pleos.kakaonavi.PleosGpsAdapter;

/** Sample adapter; subscription, validation and GPS conversion live in shared modules. */
final class PleosNaviLocationBridge {
    interface Callback {
        void onLocation(LocationData location, long count);
        void onLocationError(String message);
    }
    private final PleosLocationClient client;
    private final PleosGpsAdapter gps = new PleosGpsAdapter();
    private LocationData latest;

    PleosNaviLocationBridge(Context context, Callback callback) {
        client = new PleosLocationClient(context, new PleosLocationClient.Listener() {
            @Override public void onLocationChanged(LocationData data) {
                if (data == null) return;
                latest = data;
                callback.onLocation(data, client.getState().updateCount);
            }
            @Override public void onState(LocationState state) {
                if (state.phase == LocationState.Phase.UNSUPPORTED) callback.onLocationError("Pleos 위치 서비스가 없습니다.");
                if (state.phase == LocationState.Phase.PERMISSION_REQUIRED) callback.onLocationError("Pleos 위치 권한이 필요합니다.");
                if (state.phase == LocationState.Phase.STALE) callback.onLocationError("최신 Pleos 위치를 기다리고 있습니다.");
            }
            @Override public void onError(Exception error) { callback.onLocationError("Pleos 위치를 받지 못했습니다."); }
        });
    }
    void start() { client.startUpdates(); client.getLastKnownLocation(); }
    LocationData getFreshLocation() {
        return latest != null && LocationFix.from(latest).isFresh(System.currentTimeMillis()) ? latest : null;
    }
    void feed(KNGPSManager manager) { if (latest != null) gps.feed(manager, LocationFix.from(latest)); }
    void stop() { client.release(); latest = null; gps.reset(); }
}
