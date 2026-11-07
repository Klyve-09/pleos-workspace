package dev.klyves.pleos.location;

public final class LocationState {
    public enum Phase { IDLE, UNSUPPORTED, PERMISSION_REQUIRED, WAITING, AVAILABLE, STALE, ERROR }
    public final Phase phase;
    public final LocationFix fix;
    public final long updateCount;

    public LocationState(Phase phase, LocationFix fix, long updateCount) {
        this.phase = phase;
        this.fix = fix;
        this.updateCount = updateCount;
    }

    public static LocationState idle() { return new LocationState(Phase.IDLE, null, 0); }
}
