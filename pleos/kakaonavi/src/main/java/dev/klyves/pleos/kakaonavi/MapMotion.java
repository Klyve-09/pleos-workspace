package dev.klyves.pleos.kakaonavi;

import java.util.ArrayList;

/** A short presentation buffer for measured positions. Never predicts positions beyond the last fix. */
final class MapMotion {
    static final long PRESENTATION_DELAY_MILLIS = 1_200;

    static final class Pose {
        final double x, y;
        final float heading;

        Pose(double x, double y, float heading) {
            this.x = x;
            this.y = y;
            this.heading = heading;
        }

        boolean sameAs(Pose other) {
            return other != null && Math.hypot(x - other.x, y - other.y) < 0.01
                    && Math.abs(angleDifference(heading, other.heading)) < 0.01;
        }
    }

    private static final class Fix {
        final long timestamp, receivedAt;
        final Pose pose;

        Fix(long timestamp, long receivedAt, Pose pose) {
            this.timestamp = timestamp;
            this.receivedAt = receivedAt;
            this.pose = pose;
        }
    }

    private final ArrayList<Fix> fixes = new ArrayList<>();
    private long sourceOrigin, receivedOrigin;
    private long lastTimestamp, lastReceivedAt;
    private Fix repeatedPosition;

    boolean offer(long timestamp, long receivedAt, double x, double y, float heading) {
        if (timestamp <= 0 || !Double.isFinite(x) || !Double.isFinite(y)) return false;
        Fix previous = fixes.isEmpty() ? null : fixes.get(fixes.size() - 1);
        if (timestamp <= lastTimestamp || previous != null && receivedAt < lastReceivedAt) return false;
        float angle = Float.isFinite(heading) ? normalize(heading) : previous == null ? 0 : previous.pose.heading;
        if (previous != null) {
            long interval = timestamp - lastTimestamp;
            double distance = Math.hypot(x - previous.pose.x, y - previous.pose.y);
            if (interval > 3_000 || receivedAt - lastReceivedAt > 3_000
                    || distance > Math.max(100, interval * 0.1)) {
                reset();
            } else if (distance < 0.5) {
                // A stopped vehicle should not turn with noisy or missing GPS bearings.
                angle = previous.pose.heading;
            }
        }
        lastTimestamp = timestamp;
        lastReceivedAt = receivedAt;
        if (fixes.isEmpty()) {
            sourceOrigin = timestamp;
            receivedOrigin = receivedAt;
        } else if (Math.hypot(x - previous.pose.x, y - previous.pose.y) < 0.01) {
            // Emulator GPS echoes keep a fresh time but repeat the last route coordinate.
            // Keep them as heartbeats, without inserting a tiny stop into every moving segment.
            repeatedPosition = new Fix(timestamp, receivedAt, previous.pose);
            return false;
        } else if (repeatedPosition != null && timestamp - previous.timestamp > 1_500) {
            // Preserve the final measured stationary time when movement resumes after a real stop.
            fixes.add(repeatedPosition);
        }
        repeatedPosition = null;
        fixes.add(new Fix(timestamp, receivedAt, new Pose(x, y, angle)));
        while (fixes.size() > 8) fixes.remove(0);
        return true;
    }

    Pose sample(long frameTime) {
        if (fixes.isEmpty()) return null;
        long cursor = cursor(frameTime);
        while (fixes.size() > 2 && fixes.get(1).timestamp <= cursor) fixes.remove(0);
        Fix start = fixes.get(0), end = fixes.get(fixes.size() - 1);
        if (cursor <= start.timestamp) return start.pose;
        if (cursor >= end.timestamp) return end.pose;
        end = fixes.get(1);
        double fraction = (double) (cursor - start.timestamp) / (end.timestamp - start.timestamp);
        return new Pose(start.pose.x + (end.pose.x - start.pose.x) * fraction,
                start.pose.y + (end.pose.y - start.pose.y) * fraction,
                normalize(start.pose.heading + (float) (angleDifference(end.pose.heading, start.pose.heading) * fraction)));
    }

    boolean hasPendingFrames(long frameTime) {
        return fixes.size() > 1 && cursor(frameTime) < fixes.get(fixes.size() - 1).timestamp;
    }

    Pose latest() { return fixes.isEmpty() ? null : fixes.get(fixes.size() - 1).pose; }

    private long cursor(long frameTime) {
        return sourceOrigin + Math.max(0, frameTime - receivedOrigin) - PRESENTATION_DELAY_MILLIS;
    }

    private static float normalize(float angle) { return (angle % 360 + 360) % 360; }
    private static float angleDifference(float to, float from) { return (to - from + 540) % 360 - 180; }

    void reset() {
        fixes.clear();
        repeatedPosition = null;
        lastTimestamp = lastReceivedAt = 0;
    }
}
