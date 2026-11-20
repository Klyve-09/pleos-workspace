package dev.klyves.pleos.location;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import ai.pleos.playground.location.fused.FusedLocation;
import ai.pleos.playground.location.fused.listener.FusedLocationListener;
import ai.pleos.playground.location.fused.listener.ProximityAlertListener;
import ai.pleos.playground.location.fused.model.LocationData;
import ai.pleos.playground.location.fused.model.ProximityAlertEvent;
import ai.pleos.playground.location.fused.model.ProximityAlertRequest;

/** One foreground owner. Public methods and all consumer callbacks run on the main thread. */
public final class PleosLocationClient implements AutoCloseable {
    public static final String PERMISSION = "pleos.car.permission.FUSED_LOCATION";
    public interface Listener {
        default void onState(LocationState state) {}
        default void onLocationChanged(LocationData location) {}
        default void onError(Exception error) {}
        default void onProximityAlertRegistered(String alertId) {}
        default void onProximityTransition(ProximityAlertEvent event) {}
        default void onProximityAlertError(Exception error) {}
    }

    private final Context context;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private FusedLocation client;
    private FusedLocationListener locationListener;
    private LocationState state = LocationState.idle();
    private boolean subscribed;
    private int generation;

    public PleosLocationClient(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    public LocationState getState() { return state; }

    public boolean isSupported() {
        try { return new FusedLocation(context).isSupported(); }
        catch (RuntimeException error) { return false; }
    }

    public boolean initialize() {
        if (client != null) return true;
        if (!isSupported()) { publish(LocationState.Phase.UNSUPPORTED, null); return false; }
        if (context.checkSelfPermission(PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            publish(LocationState.Phase.PERMISSION_REQUIRED, null);
            return false;
        }
        final int token = ++generation;
        locationListener = new FusedLocationListener() {
            @Override public void onChanged(LocationData data) {
                long receivedAt = SystemClock.elapsedRealtime();
                main.post(() -> {
                    if (token != generation || client == null) return;
                    if (data == null) {
                        if (state.fix == null) publish(LocationState.Phase.WAITING, null);
                        listener.onLocationChanged(null);
                        return;
                    }
                    LocationFix fix = LocationFix.from(data);
                    if (!fix.hasValidCoordinates()) { publish(LocationState.Phase.ERROR, null); return; }
                    if (state.fix != null && fix.timestampMillis <= state.fix.timestampMillis) {
                        if (fix.timestampMillis == state.fix.timestampMillis) listener.onLocationChanged(data);
                        return;
                    }
                    state = new LocationState(fix.isFresh(System.currentTimeMillis())
                            ? LocationState.Phase.AVAILABLE : LocationState.Phase.STALE,
                            fix, state.updateCount + 1, receivedAt);
                    listener.onState(state);
                    listener.onLocationChanged(data);
                });
            }
            @Override public void onError(Exception error) {
                main.post(() -> {
                    if (token != generation || client == null) return;
                    publish(context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED
                            ? LocationState.Phase.ERROR : LocationState.Phase.PERMISSION_REQUIRED, null);
                    listener.onError(error);
                });
            }
        };
        try {
            client = new FusedLocation(context);
            client.initialize();
            publish(LocationState.Phase.WAITING, null);
            main.postDelayed(new Runnable() {
                @Override public void run() {
                    if (generation != token || client == null) return;
                    if (state.fix != null && !state.fix.isFresh(System.currentTimeMillis())
                            && state.phase == LocationState.Phase.AVAILABLE) {
                        publish(LocationState.Phase.STALE, state.fix);
                    }
                    main.postDelayed(this, 1_000);
                }
            }, 1_000);
            return true;
        } catch (RuntimeException error) {
            release();
            publish(LocationState.Phase.ERROR, null);
            listener.onError(error);
            return false;
        }
    }

    public void startUpdates() {
        if (!initialize() || subscribed) return;
        try {
            client.registerFusedLocationCallback(locationListener);
            subscribed = true;
        } catch (RuntimeException error) {
            publish(LocationState.Phase.ERROR, null);
            listener.onError(error);
        }
    }

    public void stopUpdates() {
        if (!subscribed || client == null) return;
        subscribed = false;
        try { client.unregisterFusedLocationCallback(locationListener); }
        catch (RuntimeException error) { listener.onError(error); }
    }

    public void getLastKnownLocation() {
        if (!initialize()) return;
        try { client.getLastKnownLocation(locationListener); }
        catch (RuntimeException error) { listener.onError(error); }
    }

    public void addProximityAlert(ProximityAlertRequest request) {
        if (!initialize()) return;
        final int token = generation;
        client.addProximityAlert(request, new ProximityAlertListener() {
            @Override public void onRegistered(String id) {
                main.post(() -> { if (generation == token && client != null) listener.onProximityAlertRegistered(id); });
            }
            @Override public void onTransition(ProximityAlertEvent event) {
                main.post(() -> { if (generation == token && client != null) listener.onProximityTransition(event); });
            }
            @Override public void onError(Exception error) {
                main.post(() -> { if (generation == token && client != null) listener.onProximityAlertError(error); });
            }
        });
    }

    public void removeProximityAlert(String id) {
        if (client != null) client.removeProximityAlert(id);
    }

    private void publish(LocationState.Phase phase, LocationFix fix) {
        state = new LocationState(phase, fix, state.updateCount, fix == null ? 0 : state.receivedAtElapsedMillis);
        listener.onState(state);
    }

    public void release() {
        ++generation;
        main.removeCallbacksAndMessages(null);
        FusedLocation old = client;
        client = null;
        subscribed = false;
        locationListener = null;
        if (old != null) {
            try { old.release(); } catch (RuntimeException ignored) { /* Service may already be gone. */ }
        }
        publish(LocationState.Phase.IDLE, null);
    }
    @Override public void close() { release(); }
}
