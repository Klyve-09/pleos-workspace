package dev.klyves.pleos.location;

import ai.pleos.playground.location.fused.model.LocationData;

/** WGS84 fix. Confidence is kept in its source unit, never treated as accuracy in meters. */
public final class LocationFix {
    public static final long MAX_AGE_MILLIS = 15_000;
    public final double latitude, longitude, altitude;
    public final float heading, confidence;
    public final long timestampMillis;

    public LocationFix(double latitude, double longitude, double altitude, float heading,
                       float confidence, long timestampMillis) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.altitude = altitude;
        this.heading = heading;
        this.confidence = confidence;
        this.timestampMillis = timestampMillis;
    }

    public static LocationFix from(LocationData data) {
        return new LocationFix(data.getLatitude(), data.getLongitude(), data.getAltitude(),
                data.getHeading(), data.getConfidence(), data.getTimestampMillis());
    }

    public boolean hasValidCoordinates() {
        return Double.isFinite(latitude) && Double.isFinite(longitude)
                && Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180;
    }

    public boolean isFresh(long nowMillis) {
        return hasValidCoordinates() && timestampMillis > 0
                && timestampMillis >= nowMillis - MAX_AGE_MILLIS
                && timestampMillis <= nowMillis + 5_000;
    }
}
