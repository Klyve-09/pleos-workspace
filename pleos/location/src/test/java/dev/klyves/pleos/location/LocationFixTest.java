package dev.klyves.pleos.location;

import org.junit.Test;
import static org.junit.Assert.*;

public class LocationFixTest {
    @Test public void cachedDeliveryDoesNotMakeAnOldFixFresh() {
        long now = 1_000_000;
        assertFalse(new LocationFix(37.5, 127, 0, 0, 1, now - 15_001).isFresh(now));
        assertTrue(new LocationFix(37.5, 127, 0, 0, 1, now - 15_000).isFresh(now));
    }
    @Test public void invalidCoordinatesAndClockSkewAreRejected() {
        long now = 1_000_000;
        assertFalse(new LocationFix(Double.NaN, 127, 0, 0, 1, now).isFresh(now));
        assertFalse(new LocationFix(37.5, 181, 0, 0, 1, now).isFresh(now));
        assertFalse(new LocationFix(37.5, 127, 0, 0, 1, 0).isFresh(now));
        assertFalse(new LocationFix(37.5, 127, 0, 0, 1, now + 5_001).isFresh(now));
    }
}
