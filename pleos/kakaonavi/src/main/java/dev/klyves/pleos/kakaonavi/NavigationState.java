package dev.klyves.pleos.kakaonavi;

public final class NavigationState {
    public enum Phase { STOPPED, NOT_CONFIGURED, STARTING, READY, ROUTING, GUIDING, ERROR }
    public enum Error { NONE, AUTHENTICATION, MAP, ROUTE, LOCATION, SDK, CANCELLED }
    public enum GuidanceEnd { USER_REQUEST, DESTINATION_REPLACED, JOURNEY_CHANGED, FOREGROUND_STOP, ERROR, UNKNOWN }
    public static final class RouteProgress {
        public final long routeRevision, calculatedAtUtcMillis, receivedAtElapsedMillis;
        public final int remainingMeters, remainingSeconds;

        public RouteProgress(long routeRevision, int remainingMeters, int remainingSeconds,
                             long calculatedAtUtcMillis, long receivedAtElapsedMillis) {
            this.routeRevision = routeRevision;
            this.remainingMeters = remainingMeters;
            this.remainingSeconds = remainingSeconds;
            this.calculatedAtUtcMillis = calculatedAtUtcMillis;
            this.receivedAtElapsedMillis = receivedAtElapsedMillis;
        }
    }

    /** Projected Kakao map coordinates, in KATEC. */
    public static final class MatchedPosition {
        public final double x, y;
        public final long timestampUtcMillis, receivedAtElapsedMillis;

        public MatchedPosition(double x, double y, long timestampUtcMillis, long receivedAtElapsedMillis) {
            this.x = x;
            this.y = y;
            this.timestampUtcMillis = timestampUtcMillis;
            this.receivedAtElapsedMillis = receivedAtElapsedMillis;
        }
    }
    public final Phase phase;
    public final Error error;
    public final NavigationDestination destination;
    public final int remainingMeters, remainingSeconds;
    public final String directionCode, directionNames, roadName;
    public final boolean mapReady, following;
    public final long routeRevision, routeUpdatedAtElapsedMillis;
    public final boolean guidanceStarted;
    public final GuidanceEnd guidanceEnd;
    public final RouteProgress progress;
    public final MatchedPosition matchedPosition;
    public final int mapGeneration;
    public final boolean markerError;
    /** Null when the SDK's sound player is not being observed. */
    public final Boolean guidanceAudioPlaying;

    public NavigationState(Phase phase, Error error, NavigationDestination destination,
                           int meters, int seconds, String directionCode, String directionNames,
                           String roadName, boolean mapReady, boolean following) {
        this(phase, error, destination, meters, seconds, directionCode, directionNames, roadName,
                mapReady, following, 0, 0, false, null, null, null);
    }

    public NavigationState(Phase phase, Error error, NavigationDestination destination,
                           int meters, int seconds, String directionCode, String directionNames,
                           String roadName, boolean mapReady, boolean following,
                           long routeRevision, long routeUpdatedAtElapsedMillis, boolean guidanceStarted,
                           GuidanceEnd guidanceEnd, RouteProgress progress, MatchedPosition matchedPosition) {
        this(phase, error, destination, meters, seconds, directionCode, directionNames, roadName,
                mapReady, following, routeRevision, routeUpdatedAtElapsedMillis, guidanceStarted,
                guidanceEnd, progress, matchedPosition, 0, false, null);
    }

    NavigationState(Phase phase, Error error, NavigationDestination destination,
                    int meters, int seconds, String directionCode, String directionNames,
                    String roadName, boolean mapReady, boolean following,
                    long routeRevision, long routeUpdatedAtElapsedMillis, boolean guidanceStarted,
                    GuidanceEnd guidanceEnd, RouteProgress progress, MatchedPosition matchedPosition,
                    int mapGeneration, boolean markerError, Boolean guidanceAudioPlaying) {
        this.phase = phase;
        this.error = error;
        this.destination = destination;
        this.remainingMeters = meters;
        this.remainingSeconds = seconds;
        this.directionCode = directionCode;
        this.directionNames = directionNames;
        this.roadName = roadName;
        this.mapReady = mapReady;
        this.following = following;
        this.routeRevision = routeRevision;
        this.routeUpdatedAtElapsedMillis = routeUpdatedAtElapsedMillis;
        this.guidanceStarted = guidanceStarted;
        this.guidanceEnd = guidanceEnd;
        this.progress = progress;
        this.matchedPosition = matchedPosition;
        this.mapGeneration = mapGeneration;
        this.markerError = markerError;
        this.guidanceAudioPlaying = guidanceAudioPlaying;
    }
    public static NavigationState stopped() {
        return new NavigationState(Phase.STOPPED, Error.NONE, null, -1, -1, "", "", "", false, true);
    }
}
