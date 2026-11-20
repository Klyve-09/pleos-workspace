package dev.klyves.pleos.kakaonavi;

/** Explicitly selected WGS84 destination. No speech parsing or geocoding is performed here. */
public final class NavigationDestination {
    public final String name;
    public final double latitude, longitude;
    public NavigationDestination(String name, double latitude, double longitude) {
        if (name == null || name.trim().isEmpty() || name.length() > 100
                || !Double.isFinite(latitude) || !Double.isFinite(longitude)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
            throw new IllegalArgumentException("A name and valid WGS84 coordinates are required.");
        }
        this.name = name.trim();
        this.latitude = latitude;
        this.longitude = longitude;
    }
}
