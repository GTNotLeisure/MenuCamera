package dev.menucamera.api;

import java.util.Objects;

import dev.menucamera.CameraPath;
import dev.menucamera.CameraPath.Pose;

public final class CameraTransition {

    private final Pose destination;
    private final long durationMillis;
    private final Motion motion;
    public static final Motion SMOOTH = (from, to, t) -> from.toward(to, CameraPath.ease(t));

    public CameraTransition(Pose destination, long durationMillis, Motion motion) {
        this.destination = Objects.requireNonNull(destination, "destination");
        this.motion = Objects.requireNonNull(motion, "motion");
        this.durationMillis = durationMillis;
        if (durationMillis < 0) throw new IllegalArgumentException("Negative transition duration");
    }

    public CameraTransition(Pose destination, long durationMillis) {
        this(destination, durationMillis, SMOOTH);
    }

    public CameraTransition(Pose destination) {
        this(destination, 500);
    }

    public Pose destination() {
        return destination;
    }

    public long durationMillis() {
        return durationMillis;
    }

    public Motion motion() {
        return motion;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof CameraTransition that)) return false;
        return destination.equals(that.destination) && durationMillis == that.durationMillis
            && motion.equals(that.motion);
    }

    @Override
    public int hashCode() {
        return Objects.hash(destination, durationMillis, motion);
    }

    @FunctionalInterface
    public interface Motion {

        /**
         * Returns the base camera pose at linear progress between zero and one.
         */
        Pose sample(Pose from, Pose to, double progress);
    }
}
