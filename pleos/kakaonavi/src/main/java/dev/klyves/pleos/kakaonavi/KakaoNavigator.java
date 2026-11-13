package dev.klyves.pleos.kakaonavi;

import android.animation.ValueAnimator;
import android.app.Application;
import android.content.Context;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import com.kakaomobility.knsdk.*;
import com.kakaomobility.knsdk.common.gps.KNGPSData;
import com.kakaomobility.knsdk.common.objects.KNPOI;
import com.kakaomobility.knsdk.common.soundplayer.KNSoundPlayer;
import com.kakaomobility.knsdk.common.soundplayer.KNSoundPlayerDelegate;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import kotlin.Unit;

/** Main-thread foreground engine shared by Compose and View hosts. It never owns a location subscription. */
public final class KakaoNavigator implements AutoCloseable {
    public interface Listener { void onState(NavigationState state); }
    public interface MarkerListener { void onMarkerSelected(String id, int mapGeneration); }
    // Kakao zoom values are inverse scale: halving 3f zooms in by one step.
    private static final float DEFAULT_FOLLOW_ZOOM = 1.5f;
    private static boolean installed;
    private static String authenticatedKey = "";
    private final Context context;
    private final String appKey, appVersion;
    private final float idleFollowZoom;
    private final float guidanceTilt;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final PleosGpsAdapter gps = new PleosGpsAdapter();
    private final MapMotion motion = new MapMotion();
    private final Choreographer.FrameCallback motionFrame = this::drawMotionFrame;
    private boolean motionFramePosted, motionGuiding;
    private MapMotion.Pose displayedPose;
    private MarkerListener markerListener;
    private final KakaoMarkers mapMarkers = new KakaoMarkers(main, (id, token) -> {
        if (markerListener != null) markerListener.onMarkerSelected(id, token);
    });
    private List<MapMarker> markers = Collections.emptyList();
    private String selectedMarker;
    private boolean markerError;
    private NavigationState.Phase phase = NavigationState.Phase.STOPPED;
    private NavigationState.Error error = NavigationState.Error.NONE;
    private NavigationDestination destination;
    private LocationFix fix;
    private KNMapView map;
    private KNGuidance guidance;
    private KNRoute route;
    private KNRoute renderedRoute;
    private KNMapView renderedRouteMap;
    private GuideSession guideSession;
    private KNSoundPlayerDelegate soundObserver;
    private boolean guidanceAudioPlaying;
    private long routeRevision, routeUpdatedAt;
    private boolean guidanceStarted;
    private NavigationState.GuidanceEnd guidanceEnd;
    private NavigationState.RouteProgress progress;
    private NavigationState.MatchedPosition matchedPosition;
    private int meters = -1, seconds = -1;
    private String direction = "", directionNames = "", road = "";
    private boolean active, authenticated, mapReady, mapBinding, following = true, gestures = true, night;
    private int generation, routeRequest, mapRequest;
    private BooleanSupplier pendingRoute;
    private Runnable routeTimeout;

    public KakaoNavigator(Context context, String appKey, String appVersion, Listener listener) {
        this(context, appKey, appVersion, DEFAULT_FOLLOW_ZOOM, listener);
    }

    public KakaoNavigator(Context context, String appKey, String appVersion, float idleFollowZoom,
                          Listener listener) {
        this(context, appKey, appVersion, idleFollowZoom, 0f, listener);
    }

    public KakaoNavigator(Context context, String appKey, String appVersion, float idleFollowZoom,
                          float guidanceTilt, Listener listener) {
        this.context = context.getApplicationContext();
        this.appKey = appKey;
        this.appVersion = appVersion;
        this.idleFollowZoom = idleFollowZoom;
        this.guidanceTilt = guidanceTilt;
        this.listener = listener;
    }

    public NavigationState getState() {
        Boolean audioPlaying = soundObserver != null && KNSoundPlayer.INSTANCE.getDelegate() == soundObserver
                ? guidanceAudioPlaying : null;
        return new NavigationState(phase, error, destination, meters, seconds,
                direction, directionNames, road, mapReady, following,
                routeRevision, routeUpdatedAt, guidanceStarted, guidanceEnd, progress, matchedPosition,
                mapRequest, markerError, audioPlaying);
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
        mapMarkers.detach();
        stopMotion();
        ++mapRequest;
        map = view;
        renderedRouteMap = null;
        renderedRoute = null;
        this.night = night;
        mapReady = false;
        mapBinding = false;
        cancelPendingRoute();
        publish();
        bindMap();
    }

    public void detachMap(KNMapView view) {
        if (map != view) return;
        mapMarkers.detach();
        stopMotion();
        ++mapRequest;
        map = null;
        renderedRouteMap = null;
        renderedRoute = null;
        mapReady = false;
        mapBinding = false;
        cancelPendingRoute();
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
                            mapMarkers.attach(view, request);
                            renderMarkers();
                            setGesturesEnabled(gestures);
                            renderRoute();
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
        FloatPoint point = KakaoMarkers.project(fix.latitude, fix.longitude);
        drawPosition(point, fix.heading, fix.timestampMillis, false);
    }

    private void drawPosition(FloatPoint point, float heading, long timestampMillis, boolean guiding) {
        if (motionGuiding != guiding) stopMotion();
        motionGuiding = guiding;
        long receivedAt = System.nanoTime() / 1_000_000;
        if (!motion.offer(timestampMillis, receivedAt, point.getX(), point.getY(), heading)) return;
        if (!ValueAnimator.areAnimatorsEnabled()) {
            cancelMotionFrame();
            applyPose(motion.latest());
            return;
        }
        scheduleMotionFrame();
    }

    private void scheduleMotionFrame() {
        if (motionFramePosted) return;
        motionFramePosted = true;
        Choreographer.getInstance().postFrameCallback(motionFrame);
    }

    private void drawMotionFrame(long frameTimeNanos) {
        motionFramePosted = false;
        if (!active || !mapReady || map == null) { stopMotion(); return; }
        long frameTime = frameTimeNanos / 1_000_000;
        MapMotion.Pose pose = motion.sample(frameTime);
        if (pose != null && !pose.sameAs(displayedPose)) applyPose(pose);
        if (motion.hasPendingFrames(frameTime)) scheduleMotionFrame();
    }

    private void applyPose(MapMotion.Pose pose) {
        FloatPoint point = new FloatPoint((float) pose.x, (float) pose.y);
        if (map.getUserLocation() != null) {
            map.getUserLocation().setVisible(true);
            map.getUserLocation().setCoordinate(point);
            map.getUserLocation().setAngle(pose.heading);
        }
        if (following) {
            float zoom = guidanceStarted ? DEFAULT_FOLLOW_ZOOM : idleFollowZoom;
            float tilt = guidanceStarted ? guidanceTilt : 0f;
            KNMapCameraUpdate update = new KNMapCameraUpdate().targetTo(point).zoomTo(zoom).tiltTo(tilt);
            if (guidanceStarted) update.bearingTo(pose.heading);
            // One vsync pose drives both objects; no independent SDK animation jobs or easing restarts.
            map.moveCamera(update, false, false);
        }
        displayedPose = pose;
    }

    private void cancelMotionFrame() {
        if (!motionFramePosted) return;
        Choreographer.getInstance().removeFrameCallback(motionFrame);
        motionFramePosted = false;
    }

    private void stopMotion() {
        cancelMotionFrame();
        motion.reset();
        displayedPose = null;
        motionGuiding = false;
    }

    private void renderRoute() {
        if (!mapReady || map == null) return;
        if (renderedRouteMap == map && renderedRoute == route) return;
        // A new route must not inherit the previous route's passed-section clipping state.
        map.removeRoutesAll();
        if (route != null) map.setRoute(route);
        renderedRouteMap = map;
        renderedRoute = route;
    }

    /** A confirmed destination is required; no default or inferred route is ever started. */
    public void navigate(NavigationDestination target) {
        navigate(target, () -> true);
    }

    /** The foreground host may revoke a confirmed request until SDK guidance starts. */
    public void navigate(NavigationDestination target, BooleanSupplier allowed) {
        if (!active || !authenticated || !mapReady || pendingRoute != null || !allowed.getAsBoolean()) return;
        if (!hasFreshFix()) {
            error = NavigationState.Error.LOCATION;
            publish();
            return;
        }
        stopGuidance(NavigationState.GuidanceEnd.DESTINATION_REPLACED);
        guidanceEnd = null;
        destination = target;
        pendingRoute = allowed;
        phase = NavigationState.Phase.ROUTING;
        error = NavigationState.Error.NONE;
        final int token = generation, request = ++routeRequest, mapToken = mapRequest;
        publish();
        if (!canApplyRoute(token, request, mapToken)) return;
        DoublePoint originPoint = KNSDK.INSTANCE.convertWGS84ToKATEC(fix.longitude, fix.latitude);
        DoublePoint destinationPoint = KNSDK.INSTANCE.convertWGS84ToKATEC(target.longitude, target.latitude);
        KNPOI origin = new KNPOI("Pleos", new IntPoint((int) Math.round(originPoint.getX()), (int) Math.round(originPoint.getY())));
        KNPOI end = new KNPOI(target.name, new IntPoint((int) Math.round(destinationPoint.getX()), (int) Math.round(destinationPoint.getY())));
        try {
            KNSDK.INSTANCE.makeTripWithStart(origin, end, null, "pleos", (sdkError, trip) -> {
                main.post(() -> {
                    if (!canApplyRoute(token, request, mapToken)) return;
                    if (sdkError != null || trip == null) { fail(NavigationState.Error.ROUTE); return; }
                    try {
                        routeTrip(trip, token, request, mapToken);
                    } catch (RuntimeException failure) { fail(NavigationState.Error.ROUTE); }
                });
                return Unit.INSTANCE;
            });
            routeTimeout = () -> {
                if (canApplyRoute(token, request, mapToken)) fail(NavigationState.Error.ROUTE);
            };
            main.postDelayed(routeTimeout, 30_000);
        } catch (RuntimeException failure) { fail(NavigationState.Error.ROUTE); }
    }

    private boolean hasFreshFix() {
        return fix != null && fix.isFresh(System.currentTimeMillis());
    }

    private boolean canApplyRoute(int token, int request, int mapToken) {
        if (!current(token) || routeRequest != request || pendingRoute == null) return false;
        if (!mapReady || mapRequest != mapToken || !hasFreshFix() || !pendingRoute.getAsBoolean()) {
            cancelPendingRoute();
            return false;
        }
        return true;
    }

    public void recheckPendingRoute() {
        canApplyRoute(generation, routeRequest, mapRequest);
    }

    private void cancelPendingRoute() {
        if (pendingRoute == null) return;
        stopGuidance(NavigationState.GuidanceEnd.USER_REQUEST);
        error = NavigationState.Error.CANCELLED;
        publish();
    }

    private void clearPendingRoute() {
        pendingRoute = null;
        if (routeTimeout != null) main.removeCallbacks(routeTimeout);
        routeTimeout = null;
    }

    private void routeTrip(KNTrip trip, int token, int request, int mapToken) {
        trip.routeWithPriority(KNRoutePriority.KNRoutePriority_Recommand, 0, (sdkError, routes) -> {
            main.post(() -> {
                if (!canApplyRoute(token, request, mapToken)) return;
                if (sdkError != null || routes == null || routes.isEmpty()) {
                    fail(NavigationState.Error.ROUTE);
                    return;
                }
                try {
                    route = routes.get(0);
                    guidance = KNSDK.INSTANCE.sharedGuidance();
                    if (guidance == null) { fail(NavigationState.Error.SDK); return; }
                    guideSession = new GuideSession(token, request, mapToken);
                    guidance.setGuideStateDelegate(guideSession);
                    guidance.setLocationGuideDelegate(guideSession);
                    guidance.setRouteGuideDelegate(guideSession);
                    observeGuidanceAudio();
                    gps.feed(KNSDK.INSTANCE.sharedGpsManager(), fix);
                    guidance.startWithTrip(trip, KNRoutePriority.KNRoutePriority_Recommand, 0);
                } catch (RuntimeException failure) { fail(NavigationState.Error.ROUTE); }
            });
            return Unit.INSTANCE;
        });
    }

    private void observeGuidanceAudio() {
        KNSoundPlayer player = KNSoundPlayer.INSTANCE;
        if (player.getDelegate() != null) return;
        // Observe the SDK's player without changing which guidance sounds it plays.
        soundObserver = new KNSoundPlayerDelegate() {
            private void setPlaying(boolean playing) {
                if (soundObserver != this || guidanceAudioPlaying == playing) return;
                guidanceAudioPlaying = playing;
                publish();
            }
            @Override public void soundPlayerWillPlaySounds(KNSoundPlayer value) { setPlaying(true); }
            @Override public void soundPlayerDidFinishPlaySounds(KNSoundPlayer value) { setPlaying(false); }
        };
        player.setDelegate(soundObserver);
    }

    private void clearGuidanceAudioObserver() {
        if (soundObserver == null) return;
        KNSoundPlayer player = KNSoundPlayer.INSTANCE;
        if (player.getDelegate() == soundObserver) player.setDelegate(null);
        soundObserver = null;
        guidanceAudioPlaying = false;
    }

    public void setGesturesEnabled(boolean enabled) {
        boolean changed = gestures != enabled;
        gestures = enabled;
        if (mapReady && map != null) {
            map.setUsePanningGesture(enabled);
            map.setUseZoomGesture(enabled);
            map.setUseBearingGesture(enabled);
            map.setUseTiltGesture(enabled);
        }
        if (changed) {
            renderMarkers();
            if (!enabled) {
                if (!following) followLocation();
                recheckPendingRoute();
            }
        }
    }

    public void setMarkerListener(MarkerListener listener) { markerListener = listener; }

    public void setMarkers(List<MapMarker> values, String selectedId) {
        if (markers.equals(values) && Objects.equals(selectedMarker, selectedId)) return;
        markers = new ArrayList<>(values);
        selectedMarker = selectedId;
        renderMarkers();
    }

    private void renderMarkers() {
        boolean failed = false;
        try {
            mapMarkers.update(markers, selectedMarker, gestures);
        } catch (RuntimeException failure) {
            failed = true;
            Log.w("PleosKakaoNavi", "Could not update host markers");
        }
        if (markerError != failed) {
            markerError = failed;
            publish();
        }
    }

    public void showMarker(String id) {
        if (!gestures || map == null || !mapReady || !hasFreshFix()) return;
        FloatPoint target = mapMarkers.position(id);
        if (target == null || map.getWidth() < 100 || map.getHeight() < 100) return;
        FloatPoint origin = KakaoMarkers.project(fix.latitude, fix.longitude);
        // Give coincident or very close points a useful street-level viewport.
        FloatPoint min = new FloatPoint(Math.min(origin.getX(), target.getX()) - 30,
                Math.min(origin.getY(), target.getY()) - 30);
        FloatPoint max = new FloatPoint(Math.max(origin.getX(), target.getX()) + 30,
                Math.max(origin.getY(), target.getY()) + 30);
        showRegion(new KNMapCoordinateRegion().initWithMinMax(min, max), 32);
    }

    public void followLocation() {
        following = true;
        if (mapReady && map != null && displayedPose != null) applyPose(displayedPose);
        else drawFix();
        publish();
    }

    public void showOverview() {
        if (map == null || !mapReady || route == null || map.getWidth() < 100 || map.getHeight() < 100) return;
        showRegion(new KNMapCoordinateRegion().initWithRoute(Collections.singletonList(route)), 24);
    }

    private void showRegion(KNMapCoordinateRegion region, int paddingDp) {
        following = false;
        float pad = Math.min(paddingDp * map.getResources().getDisplayMetrics().density,
                Math.min(map.getWidth(), map.getHeight()) / 4f);
        map.moveCamera(new KNMapCameraUpdate().fitTo(region,
                new RectF(pad, pad, map.getWidth() - pad, map.getHeight() - pad)).bearingTo(0f).tiltTo(0f), false, false);
        publish();
    }

    public void stopGuidance() {
        if (pendingRoute != null) cancelPendingRoute();
        else stopGuidance(NavigationState.GuidanceEnd.USER_REQUEST);
    }

    public void stopGuidance(NavigationState.GuidanceEnd reason) {
        ++routeRequest;
        stopMotion();
        clearPendingRoute();
        guideSession = null;
        clearGuidanceAudioObserver();
        boolean wasGuiding = guidanceStarted;
        if (wasGuiding) guidanceEnd = reason;
        guidanceStarted = false;
        if (guidance != null) {
            guidance.setGuideStateDelegate(null);
            guidance.setLocationGuideDelegate(null);
            guidance.setRouteGuideDelegate(null);
            guidance.stop();
            guidance = null;
        }
        if (mapReady && map != null) {
            map.removeRoutesAll();
            if (wasGuiding && guidanceTilt != 0f) {
                map.moveCamera(new KNMapCameraUpdate().tiltTo(0f), false, false);
            }
        }
        renderedRoute = null;
        renderedRouteMap = null;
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
        mapMarkers.detach();
        markerError = false;
        following = true;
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
        private final int token, request, mapToken;

        GuideSession(int token, int request, int mapToken) {
            this.token = token;
            this.request = request;
            this.mapToken = mapToken;
        }

        private void onGuide(KNGuidance source, Runnable action) {
            main.post(() -> {
                if (active && guidanceStarted && guideSession == this && guidance == source) {
                    action.run();
                    publish();
                }
            });
        }

        @Override public void guidanceGuideStarted(KNGuidance value) {
            main.post(() -> {
                if (guideSession != this || guidance != value || !canApplyRoute(token, request, mapToken)) return;
                clearPendingRoute();
                guidanceStarted = true;
                stopMotion();
                phase = NavigationState.Phase.GUIDING;
                markRouteUpdated();
                meters = route.getTotalDist();
                seconds = route.getTotalTime();
                following = true;
                drawFix();
                renderRoute();
                publish();
            });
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
                renderRoute();
            });
        }
        @Override public void guidanceGuideEnded(KNGuidance value) {
            main.post(() -> {
                if (guideSession != this || guidance != value) return;
                if (pendingRoute != null) fail(NavigationState.Error.ROUTE);
                else stopGuidance(NavigationState.GuidanceEnd.UNKNOWN);
            });
        }
        @Override public void guidanceDidUpdateRoutes(KNGuidance value, List<KNRoute> routes, KNMultiRouteInfo info) {
            onGuide(value, () -> {
                if (routes != null && !routes.isEmpty()) {
                    if (routeUpdatedAt == 0) markRouteUpdated();
                    else if (route != routes.get(0)) progress = null;
                    route = routes.get(0);
                    renderRoute();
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
                    drawPosition(point, gpsData.getAngle(), gpsData.getTimestamp() == null
                            ? calculatedAt : gpsData.getTimestamp().getTimeInMillis(), true);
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
