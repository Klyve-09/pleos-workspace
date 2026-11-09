package dev.klyves.pleos.kakaonavi;

import android.app.Application;
import android.content.Context;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import com.kakaomobility.knsdk.*;
import com.kakaomobility.knsdk.common.gps.KNGPSData;
import com.kakaomobility.knsdk.common.objects.KNPOI;
import com.kakaomobility.knsdk.common.util.*;
import com.kakaomobility.knsdk.guidance.knguidance.*;
import com.kakaomobility.knsdk.guidance.knguidance.common.KNLocation;
import com.kakaomobility.knsdk.guidance.knguidance.locationguide.KNGuide_Location;
import com.kakaomobility.knsdk.guidance.knguidance.routeguide.KNGuide_Route;
import com.kakaomobility.knsdk.guidance.knguidance.routeguide.objects.KNDirection;
import com.kakaomobility.knsdk.guidance.knguidance.routeguide.objects.KNMultiRouteInfo;
import com.kakaomobility.knsdk.map.knmapview.KNMapView;
import com.kakaomobility.knsdk.map.knmaprenderer.objects.KNMapCameraUpdate;
import com.kakaomobility.knsdk.map.knmaprenderer.objects.KNMapCoordinateRegion;
import com.kakaomobility.knsdk.map.uicustomsupport.renewal.theme.base.KNMapTheme;
import com.kakaomobility.knsdk.trip.kntrip.KNTrip;
import com.kakaomobility.knsdk.trip.kntrip.knroute.KNRoute;
import dev.klyves.pleos.location.LocationFix;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import kotlin.Unit;

/** Main-thread foreground engine shared by Compose and View hosts. It never owns a location subscription. */
public final class KakaoNavigator implements AutoCloseable {
    public interface Listener { void onState(NavigationState state); }
    private static boolean installed;
    private static String authenticatedKey = "";
    private final Context context;
    private final String appKey, appVersion;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final PleosGpsAdapter gps = new PleosGpsAdapter();
    private NavigationState.Phase phase = NavigationState.Phase.STOPPED;
    private NavigationState.Error error = NavigationState.Error.NONE;
    private NavigationDestination destination;
    private LocationFix fix;
    private KNMapView map;
    private KNGuidance guidance;
    private KNRoute route;
    private GuideSession guideSession;
    private long routeRevision, routeUpdatedAt;
    private boolean guidanceStarted;
    private NavigationState.GuidanceEnd guidanceEnd;
    private NavigationState.RouteProgress progress;
    private NavigationState.MatchedPosition matchedPosition;
    private int meters = -1, seconds = -1;
    private String direction = "", directionNames = "", road = "";
    private boolean active, authenticated, mapReady, mapBinding, following = true, gestures = true, night;
    private int generation, routeRequest, mapRequest;

    public KakaoNavigator(Context context, String appKey, String appVersion, Listener listener) {
        this.context = context.getApplicationContext();
        this.appKey = appKey;
        this.appVersion = appVersion;
        this.listener = listener;
    }

    public NavigationState getState() {
        return new NavigationState(phase, error, destination, meters, seconds,
                direction, directionNames, road, mapReady, following,
                routeRevision, routeUpdatedAt, guidanceStarted, guidanceEnd, progress, matchedPosition);
    }

    private void publish() { listener.onState(getState()); }
    private boolean current(int token) { return active && generation == token; }

    public static synchronized void install(Application application) {
        if (!installed) {
            KNSDK.INSTANCE.install(application, new File(application.getFilesDir(), "kakao-navigation").getPath());
            installed = true;
        }
    }

    public void start() {
        if (active) return;
        active = true;
        guidanceEnd = null;
        final int token = ++generation;
        if (appKey == null || appKey.trim().isEmpty() || appKey.equals("your_app_key")) {
            phase = NavigationState.Phase.NOT_CONFIGURED;
            publish();
            return;
        }
        phase = NavigationState.Phase.STARTING;
        error = NavigationState.Error.NONE;
        publish();
        try {
            install((Application) context);
            if (appKey.equals(authenticatedKey)) {
                authenticated = true;
                ready();
                return;
            }
            String userId = context.getSharedPreferences("kakao-navigation", Context.MODE_PRIVATE).getString("userId", null);
            if (userId == null) {
                userId = UUID.randomUUID().toString();
                context.getSharedPreferences("kakao-navigation", Context.MODE_PRIVATE).edit().putString("userId", userId).apply();
            }
            KNSDK.INSTANCE.initializeWithAppKey(appKey, appVersion, "pleos", userId,
                    KNLanguageType.KNLanguageType_KOREAN, sdkError -> {
                        main.post(() -> {
                            if (!current(token)) return;
                            if (sdkError != null) {
                                Log.w("PleosKakaoNavi", "Navigation authentication failed: " + sdkError.getCode());
                                fail(NavigationState.Error.AUTHENTICATION);
                            } else {
                                authenticatedKey = appKey;
                                authenticated = true;
                                ready();
                            }
                        });
                        return Unit.INSTANCE;
                    });
        } catch (RuntimeException | LinkageError failure) { fail(NavigationState.Error.SDK); }
    }

    private void ready() {
        KNSDK.INSTANCE.handleWillEnterForeground();
        KNSDK.INSTANCE.handleDidBecomeActive();
        phase = NavigationState.Phase.READY;
        publish();
        if (fix != null) gps.feed(KNSDK.INSTANCE.sharedGpsManager(), fix);
        bindMap();
    }

    public void attachMap(KNMapView view, boolean night) {
        if (map == view) {
            if (this.night != night && mapReady) {
                view.setMapTheme(night ? KNMapTheme.Companion.driveNight() : KNMapTheme.Companion.driveDay());
            }
            this.night = night;
            return;
        }
        ++mapRequest;
        map = view;
        this.night = night;
        mapReady = false;
        mapBinding = false;
        bindMap();
    }

    public void detachMap(KNMapView view) {
        if (map != view) return;
        ++mapRequest;
        map = null;
        mapReady = false;
        mapBinding = false;
        publish();
    }

    private void bindMap() {
        if (!active || !authenticated || map == null || mapBinding || mapReady) return;
        final int token = generation, request = ++mapRequest;
        final KNMapView view = map;
        mapBinding = true;
        try {
            KNSDK.INSTANCE.bindingMapView(view,
                    night ? KNMapTheme.Companion.driveNight() : KNMapTheme.Companion.driveDay(), sdkError -> {
                        main.post(() -> {
                            if (!current(token) || mapRequest != request || map != view) return;
                            mapBinding = false;
                            if (sdkError != null) { fail(NavigationState.Error.MAP); return; }
                            mapReady = true;
                            setGesturesEnabled(gestures);
                            if (route != null) view.setRoute(route);
                            drawFix();
                            publish();
                        });
                        return Unit.INSTANCE;
                    });
        } catch (RuntimeException | LinkageError failure) {
            mapBinding = false;
            fail(NavigationState.Error.MAP);
        }
    }

    public void updateLocation(LocationFix value) {
        if (value == null || !value.isFresh(System.currentTimeMillis())) return;
        if (fix != null && value.timestampMillis < fix.timestampMillis) return;
        fix = value;
        if (!active || !authenticated) return;
        gps.feed(KNSDK.INSTANCE.sharedGpsManager(), value);
        if (guidance == null) drawFix();
    }

    private void drawFix() {
        if (!mapReady || map == null || fix == null || !fix.isFresh(System.currentTimeMillis())) return;
        DoublePoint p = KNSDK.INSTANCE.convertWGS84ToKATEC(fix.longitude, fix.latitude);
        FloatPoint point = new FloatPoint((float) p.getX(), (float) p.getY());
        if (map.getUserLocation() != null) {
            map.getUserLocation().setVisible(true);
            map.getUserLocation().animate(point, fix.heading, 500L, false);
        }
        if (following) map.moveCamera(new KNMapCameraUpdate().targetTo(point).zoomTo(3f).tiltTo(0f), false, false);
    }

    /** A confirmed destination is required; no default or inferred route is ever started. */
    public void navigate(NavigationDestination target) {
        if (!active || !authenticated || !mapReady) return;
        if (fix == null || !fix.isFresh(System.currentTimeMillis())) {
            error = NavigationState.Error.LOCATION;
            publish();
            return;
        }
        stopGuidance(NavigationState.GuidanceEnd.DESTINATION_REPLACED);
        guidanceEnd = null;
        destination = target;
        phase = NavigationState.Phase.ROUTING;
        error = NavigationState.Error.NONE;
        publish();
        final int token = generation, request = ++routeRequest;
        DoublePoint originPoint = KNSDK.INSTANCE.convertWGS84ToKATEC(fix.longitude, fix.latitude);
        DoublePoint destinationPoint = KNSDK.INSTANCE.convertWGS84ToKATEC(target.longitude, target.latitude);
        KNPOI origin = new KNPOI("Pleos", new IntPoint((int) Math.round(originPoint.getX()), (int) Math.round(originPoint.getY())));
        KNPOI end = new KNPOI(target.name, new IntPoint((int) Math.round(destinationPoint.getX()), (int) Math.round(destinationPoint.getY())));
        try {
            KNSDK.INSTANCE.makeTripWithStart(origin, end, null, "pleos", (sdkError, trip) -> {
                main.post(() -> {
                    if (!current(token) || routeRequest != request) return;
                    if (sdkError != null || trip == null) { fail(NavigationState.Error.ROUTE); return; }
                    routeTrip(trip, token, request);
                });
                return Unit.INSTANCE;
            });
            main.postDelayed(() -> {
                if (current(token) && routeRequest == request && phase == NavigationState.Phase.ROUTING) {
                    ++routeRequest;
                    fail(NavigationState.Error.ROUTE);
                }
            }, 30_000);
        } catch (RuntimeException failure) { fail(NavigationState.Error.ROUTE); }
    }

    private void routeTrip(KNTrip trip, int token, int request) {
        trip.routeWithPriority(KNRoutePriority.KNRoutePriority_Recommand, 0, (sdkError, routes) -> {
            main.post(() -> {
                if (!current(token) || routeRequest != request) return;
                if (sdkError != null || routes == null || routes.isEmpty() || map == null || !mapReady) {
                    fail(NavigationState.Error.ROUTE);
                    return;
                }
                route = routes.get(0);
                map.setRoute(route);
                guidance = KNSDK.INSTANCE.sharedGuidance();
                if (guidance == null) { fail(NavigationState.Error.SDK); return; }
                guideSession = new GuideSession();
                guidance.setGuideStateDelegate(guideSession);
                guidance.setLocationGuideDelegate(guideSession);
                guidance.setRouteGuideDelegate(guideSession);
                markRouteUpdated();
                meters = route.getTotalDist();
                seconds = route.getTotalTime();
                following = true;
                gps.feed(KNSDK.INSTANCE.sharedGpsManager(), fix);
                phase = NavigationState.Phase.GUIDING;
                guidance.startWithTrip(trip, KNRoutePriority.KNRoutePriority_Recommand, 0);
                publish();
            });
            return Unit.INSTANCE;
        });
    }

    public void setGesturesEnabled(boolean enabled) {
        gestures = enabled;
        if (mapReady && map != null) {
            map.setUsePanningGesture(enabled);
            map.setUseZoomGesture(enabled);
            map.setUseBearingGesture(enabled);
            map.setUseTiltGesture(enabled);
        }
    }

    public void followLocation() { following = true; drawFix(); publish(); }

    public void showOverview() {
        if (map == null || !mapReady || route == null || map.getWidth() < 100 || map.getHeight() < 100) return;
        following = false;
        float pad = 24 * context.getResources().getDisplayMetrics().density;
        map.moveCamera(new KNMapCameraUpdate().fitTo(new KNMapCoordinateRegion().initWithRoute(Collections.singletonList(route)),
                new RectF(pad, pad, map.getWidth() - pad, map.getHeight() - pad)).bearingTo(0f).tiltTo(0f), false, false);
        publish();
    }

    public void stopGuidance() {
        stopGuidance(NavigationState.GuidanceEnd.USER_REQUEST);
    }

    public void stopGuidance(NavigationState.GuidanceEnd reason) {
        ++routeRequest;
        guideSession = null;
        if (guidanceStarted) guidanceEnd = reason;
        guidanceStarted = false;
        if (guidance != null) {
            guidance.setGuideStateDelegate(null);
            guidance.setLocationGuideDelegate(null);
            guidance.setRouteGuideDelegate(null);
            guidance.stop();
            guidance = null;
        }
        if (mapReady && map != null) map.removeRoutesAll();
        destination = null;
        route = null;
        progress = null;
        matchedPosition = null;
        routeUpdatedAt = 0;
        meters = seconds = -1;
        direction = directionNames = road = "";
        error = NavigationState.Error.NONE;
        if (active && authenticated) phase = NavigationState.Phase.READY;
        publish();
    }

    private void fail(NavigationState.Error reason) {
        stopGuidance(NavigationState.GuidanceEnd.ERROR);
        error = reason;
        phase = NavigationState.Phase.ERROR;
        publish();
    }

    public void stop() {
        active = false;
        ++generation;
        ++mapRequest;
        main.removeCallbacksAndMessages(null);
        stopGuidance(NavigationState.GuidanceEnd.FOREGROUND_STOP);
        if (authenticated) {
            KNSDK.INSTANCE.handleWillResignActive();
            KNSDK.INSTANCE.handleDidEnterBackground();
        }
        authenticated = false;
        mapReady = mapBinding = false;
        fix = null;
        gps.reset();
        phase = NavigationState.Phase.STOPPED;
        publish();
    }
    @Override public void close() { stop(); }

    private void markRouteUpdated() {
        ++routeRevision;
        routeUpdatedAt = SystemClock.elapsedRealtime();
        progress = null;
        matchedPosition = null;
    }

    private final class GuideSession implements KNGuidance_GuideStateDelegate,
            KNGuidance_LocationGuideDelegate, KNGuidance_RouteGuideDelegate {
        private void onGuide(KNGuidance source, Runnable action) {
            main.post(() -> {
                if (active && guideSession == this && guidance == source) { action.run(); publish(); }
            });
        }

        @Override public void guidanceGuideStarted(KNGuidance value) {
            onGuide(value, () -> guidanceStarted = true);
        }
        @Override public void guidanceCheckingRouteChange(KNGuidance value) {}
        @Override public void guidanceRouteUnchanged(KNGuidance value) {}
        @Override public void guidanceRouteUnchangedWithError(KNGuidance value, com.kakaomobility.knsdk.common.objects.KNError error) {}
        @Override public void guidanceOutOfRoute(KNGuidance value) {
            onGuide(value, () -> {
                meters = seconds = -1;
                progress = null;
                direction = directionNames = "";
            });
        }
        @Override public void guidanceRouteChanged(KNGuidance value, KNRoute oldRoute, KNLocation oldLocation,
                KNRoute newRoute, KNLocation newLocation, KNGuideRouteChangeReason reason) {
            onGuide(value, () -> {
                route = newRoute;
                if (newRoute == null) {
                    routeUpdatedAt = 0;
                    progress = null;
                    matchedPosition = null;
                } else {
                    markRouteUpdated();
                }
                direction = directionNames = road = "";
                meters = newRoute == null ? -1 : newRoute.getTotalDist();
                seconds = newRoute == null ? -1 : newRoute.getTotalTime();
                if (mapReady && map != null && route != null) map.setRoute(route);
            });
        }
        @Override public void guidanceGuideEnded(KNGuidance value) {
            onGuide(value, () -> stopGuidance(NavigationState.GuidanceEnd.UNKNOWN));
        }
        @Override public void guidanceDidUpdateRoutes(KNGuidance value, List<KNRoute> routes, KNMultiRouteInfo info) {
            onGuide(value, () -> {
                if (routes != null && !routes.isEmpty()) {
                    if (routeUpdatedAt == 0) markRouteUpdated();
                    else if (route != routes.get(0)) progress = null;
                    route = routes.get(0);
                    if (mapReady && map != null) map.setRoute(route);
                }
            });
        }
        @Override public void guidanceDidUpdateIndoorRoute(KNGuidance value, KNRoute route) {}
        @Override public void guidanceDidUpdateLocation(KNGuidance value, KNGuide_Location update) {
            long receivedAt = SystemClock.elapsedRealtime();
            long calculatedAt = System.currentTimeMillis();
            onGuide(value, () -> {
                KNLocation location = update.getLocationForPrimaryRoute();
                if (location != null && location.getRoute() != route) return;
                KNGPSData matched = update.getGpsMatched();
                KNGPSData gpsData = matched != null ? matched : update.getGpsOrigin();
                matchedPosition = matched != null && matched.getPos() != null
                        ? new NavigationState.MatchedPosition(matched.getPos().getX(), matched.getPos().getY(),
                        matched.getTimestamp() == null ? 0 : matched.getTimestamp().getTimeInMillis(), receivedAt)
                        : null;
                if (mapReady && map != null && gpsData != null) {
                    FloatPoint point = new FloatPoint((float) gpsData.getPos().getX(), (float) gpsData.getPos().getY());
                    map.setGpsOrigin(update.getGpsOrigin());
                    map.setGpsMatched(update.getGpsMatched());
                    if (map.getUserLocation() != null) {
                        map.getUserLocation().setVisible(true);
                        map.getUserLocation().animate(point, gpsData.getAngle(), 500L, false);
                    }
                    if (following) map.moveCamera(new KNMapCameraUpdate().targetTo(point).zoomTo(3f)
                            .bearingTo(gpsData.getAngle()).tiltTo(0f), false, false);
                }
                if (location != null && route != null) {
                    meters = route.remainDistFromLocation(location);
                    seconds = route.remainTimeFromLocation(location);
                    progress = new NavigationState.RouteProgress(routeRevision, meters, seconds, calculatedAt, receivedAt);
                    road = location.getRoadName() == null ? "" : location.getRoadName();
                    if (mapReady && map != null) map.cullPassedRoute(location, false);
                } else progress = null;
            });
        }
        @Override public void guidanceDidUpdateRouteGuide(KNGuidance value, KNGuide_Route update) {
            onGuide(value, () -> {
                KNDirection next = update.getCurDirection();
                if (next != null && next.getRgCode() == KNRGCode.KNRGCode_Start && update.getNextDirection() != null) next = update.getNextDirection();
                if (next != null) {
                    direction = next.getRgCode() == null ? "" : next.getRgCode().name();
                    directionNames = next.getDirectionNames() == null ? "" : android.text.TextUtils.join(" · ", next.getDirectionNames());
                }
            });
        }
    }
}
