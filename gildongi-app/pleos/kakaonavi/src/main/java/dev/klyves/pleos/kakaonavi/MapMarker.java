package dev.klyves.pleos.kakaonavi;

import java.util.Objects;

/** Host-owned marker identity and WGS84 position. */
public final class MapMarker {
    public final String id, label;
    public final double latitude, longitude;
    public final long revision;

    public MapMarker(String id, String label, double latitude, double longitude, long revision) {
        if (id == null || id.trim().isEmpty() || label == null || label.trim().isEmpty()
                || !Double.isFinite(latitude) || !Double.isFinite(longitude)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180
                || (latitude == 0 && longitude == 0)) {
            throw new IllegalArgumentException("A marker requires an ID, label and WGS84 position.");
        }
        this.id = id;
        this.label = label;
        this.latitude = latitude;
        this.longitude = longitude;
        this.revision = revision;
    }

    @Override public boolean equals(Object other) {
        if (!(other instanceof MapMarker)) return false;
        MapMarker marker = (MapMarker) other;
        return revision == marker.revision && id.equals(marker.id) && label.equals(marker.label)
                && Double.compare(latitude, marker.latitude) == 0
                && Double.compare(longitude, marker.longitude) == 0;
    }

    @Override public int hashCode() {
        return Objects.hash(id, label, latitude, longitude, revision);
    }
}
