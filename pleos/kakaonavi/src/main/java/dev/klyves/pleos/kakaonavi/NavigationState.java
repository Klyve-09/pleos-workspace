package dev.klyves.pleos.kakaonavi;

public final class NavigationState {
    public enum Phase { STOPPED, NOT_CONFIGURED, STARTING, READY, ROUTING, GUIDING, ERROR }
    public enum Error { NONE, AUTHENTICATION, MAP, ROUTE, LOCATION, SDK }
    public final Phase phase;
    public final Error error;
    public final NavigationDestination destination;
    public final int remainingMeters, remainingSeconds;
    public final String directionCode, directionNames, roadName;
    public final boolean mapReady, following;

    public NavigationState(Phase phase, Error error, NavigationDestination destination,
                           int meters, int seconds, String directionCode, String directionNames,
                           String roadName, boolean mapReady, boolean following) {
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
    }
    public static NavigationState stopped() {
        return new NavigationState(Phase.STOPPED, Error.NONE, null, -1, -1, "", "", "", false, true);
    }
}
