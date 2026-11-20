package dev.klyves.pleos.kakaonavi;

import org.junit.Test;
import static org.junit.Assert.*;

public class NavigationDestinationTest {
    @Test public void onlyExplicitNamedWgs84DestinationsAreAccepted() {
        assertEquals("서울역", new NavigationDestination(" 서울역 ", 37.5547, 126.9707).name);
        for (double[] value : new double[][]{{91, 127}, {37, 181}, {Double.NaN, 127}}) {
            try {
                new NavigationDestination("destination", value[0], value[1]);
                fail("Invalid coordinates must not reach the routing SDK.");
            } catch (IllegalArgumentException expected) { }
        }
        try {
            new NavigationDestination(" ", 37, 127);
            fail("Unnamed routes must not be started.");
        } catch (IllegalArgumentException expected) { }
    }
}
