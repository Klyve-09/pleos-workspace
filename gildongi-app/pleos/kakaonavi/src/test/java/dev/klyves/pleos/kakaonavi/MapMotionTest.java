package dev.klyves.pleos.kakaonavi;

import org.junit.Test;
import static org.junit.Assert.*;

public class MapMotionTest {
    @Test public void oneHertzPositionsAdvanceAtConstantSpeedAcrossFixBoundaries() {
        MapMotion motion = new MapMotion();
        motion.offer(10_000, 0, 300_000, 550_000, 90);
        motion.offer(11_000, 1_000, 300_010, 550_000, 90);
        motion.offer(12_000, 2_000, 300_020, 550_000, 90);
        double previous = motion.sample(1_200).x;
        for (long frame = 1_300; frame <= 3_200; frame += 100) {
            MapMotion.Pose pose = motion.sample(frame);
            assertEquals("No pause or restart at the next GPS fix", 1, pose.x - previous, 0.0001);
            previous = pose.x;
        }
    }

    @Test public void callbackJitterDoesNotShiftThePresentationClock() {
        MapMotion motion = new MapMotion();
        motion.offer(10_000, 0, 300_000, 550_000, 90);
        motion.offer(11_000, 1_150, 300_010, 550_000, 90);
        assertEquals(300_000, motion.sample(1_200).x, 0.0001);
        assertEquals(300_009, motion.sample(2_100).x, 0.0001);
        motion.offer(12_000, 2_150, 300_020, 550_000, 90);
        assertEquals(300_009.5, motion.sample(2_150).x, 0.0001);
        assertEquals(300_010.5, motion.sample(2_250).x, 0.0001);
    }

    @Test public void emulatorEchoesDoNotInsertShortStopsBetweenMovingCoordinates() {
        MapMotion motion = new MapMotion();
        motion.offer(10_000, 0, 300_000, 550_000, 90);
        assertFalse(motion.offer(10_250, 250, 300_000, 550_000, 90));
        motion.offer(11_000, 1_000, 300_010, 550_000, 90);
        assertFalse(motion.offer(11_420, 1_420, 300_010, 550_000, 90));
        motion.offer(12_000, 2_000, 300_020, 550_000, 90);
        assertEquals(300_001, motion.sample(1_300).x, 0.0001);
        assertEquals(300_005, motion.sample(1_700).x, 0.0001);
        assertEquals(300_011, motion.sample(2_300).x, 0.0001);
        assertEquals(300_015, motion.sample(2_700).x, 0.0001);
    }

    @Test public void repeatedStationaryHeartbeatsDoNotEraseARealStopBeforeRestarting() {
        MapMotion motion = new MapMotion();
        motion.offer(10_000, 0, 300_000, 550_000, 90);
        motion.offer(11_000, 1_000, 300_010, 550_000, 90);
        for (long time = 12_000; time <= 20_000; time += 1_000) {
            assertFalse(motion.offer(time, time - 10_000, 300_010, 550_000, 0));
        }
        assertEquals(300_010, motion.sample(10_000).x, 0.0001);
        assertFalse(motion.hasPendingFrames(10_000));
        motion.offer(21_000, 11_000, 300_020, 550_000, 90);
        assertEquals(300_010, motion.sample(11_000).x, 0.0001);
        assertEquals(300_015, motion.sample(11_700).x, 0.0001);
    }

    @Test public void bearingsCrossNorthByTheShortAngleAndStayStillWhenParked() {
        MapMotion motion = new MapMotion();
        motion.offer(10_000, 0, 300_000, 550_000, 359);
        motion.offer(11_000, 1_000, 300_010, 550_000, 1);
        assertEquals(0, motion.sample(1_700).heading, 0.001);
        motion.offer(12_000, 2_000, 300_010, 550_000, 180);
        assertEquals(1, motion.sample(3_200).heading, 0.001);
    }

    @Test public void missingFixesStopAtTheLastMeasuredPositionWithoutPrediction() {
        MapMotion motion = new MapMotion();
        motion.offer(10_000, 0, 300_000, 550_000, 90);
        motion.offer(11_000, 1_000, 300_010, 550_000, 90);
        assertTrue(motion.hasPendingFrames(2_000));
        assertEquals(300_010, motion.sample(10_000).x, 0.0001);
        assertFalse(motion.hasPendingFrames(10_000));
        motion.offer(20_000, 10_000, 300_100, 550_000, 180);
        assertEquals(300_100, motion.sample(10_000).x, 0.0001);
    }

    @Test public void recordingCutsSnapInsteadOfSweepingAcrossUnobservedRoads() {
        MapMotion motion = new MapMotion();
        motion.offer(10_000, 0, 300_000, 550_000, 90);
        motion.offer(11_000, 1_000, 304_110, 550_000, 180);
        assertEquals(304_110, motion.sample(1_000).x, 0.0001);
        assertFalse(motion.hasPendingFrames(1_000));
        motion.offer(12_000, 2_000, 304_120, 550_000, 180);
        assertEquals(304_115, motion.sample(2_700).x, 0.0001);
    }

    @Test public void duplicatesOldFixesAndInvalidCoordinatesLeavePlaybackUntouched() {
        MapMotion motion = new MapMotion();
        motion.offer(10_000, 0, 300_000, 550_000, 90);
        motion.offer(11_000, 1_000, 300_010, 550_000, 90);
        assertFalse(motion.offer(11_000, 1_050, 300_020, 550_000, 180));
        assertFalse(motion.offer(10_500, 1_100, 300_020, 550_000, 180));
        assertFalse(motion.offer(12_000, 2_000, Double.NaN, 550_000, 180));
        assertEquals(300_005, motion.sample(1_700).x, 0.0001);
    }

    @Test public void mapReplacementDiscardsTheOldClockAndPosition() {
        MapMotion motion = new MapMotion();
        motion.offer(10_000, 0, 300_000, 550_000, 90);
        motion.reset();
        assertNull(motion.sample(100));
        assertFalse(motion.hasPendingFrames(100));
        motion.offer(5_000, 100, 200_000, 500_000, Float.NaN);
        assertEquals(200_000, motion.sample(100).x, 0.0001);
        assertEquals(0, motion.sample(100).heading, 0.001);
    }
}
