package dev.klyves.pleos.kakaonavi;

import android.location.Location;
import com.kakaomobility.knsdk.common.gps.KNGPSManager;
import dev.klyves.pleos.location.LocationFix;

/** Source confidence has no meter unit. Navigation accuracy defaults remain explicit demo estimates. */
public final class PleosGpsAdapter {
    private LocationFix previous;
    public void feed(KNGPSManager manager, LocationFix fix) {
        if (manager == null || fix == null || !fix.isFresh(System.currentTimeMillis())) return;
        if (previous != null && fix.timestampMillis <= previous.timestampMillis) return;
        // Extended Controls can echo the same coordinate between its 1 Hz route points.
        // Do not turn that short echo into a zero-speed fix, then an inflated next-segment speed.
        if (previous != null && fix.timestampMillis - previous.timestampMillis < 750
                && fix.latitude == previous.latitude && fix.longitude == previous.longitude) return;
        float speed = 0;
        if (previous != null) {
            long delta = fix.timestampMillis - previous.timestampMillis;
            if (delta > 0 && delta <= LocationFix.MAX_AGE_MILLIS) {
                float[] meters = new float[1];
                Location.distanceBetween(previous.latitude, previous.longitude, fix.latitude, fix.longitude, meters);
                float estimate = meters[0] * 1000 / delta;
                if (estimate <= 100) speed = estimate;
            }
        }
        float heading = Float.isFinite(fix.heading) ? (fix.heading % 360 + 360) % 360 : 0;
        manager.setExternalGps(fix.timestampMillis, fix.latitude, fix.longitude,
                Double.isFinite(fix.altitude) ? fix.altitude : 0, speed, heading, 30f, 10f, 45f, null);
        if (previous == null || fix.timestampMillis > previous.timestampMillis) previous = fix;
    }
    public void reset() { previous = null; }
}
