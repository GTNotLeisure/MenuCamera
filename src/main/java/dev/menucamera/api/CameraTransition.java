package dev.menucamera.api;

import dev.menucamera.CameraPath;
import dev.menucamera.CameraPath.Pose;

import java.util.Objects;

/**
 * A destination in cave coordinates and the motion used to reach it.
 */
public record CameraTransition(Pose destination, long durationMillis, Motion motion) {
    public static final Motion SMOOTH = (from, to, t) -> from.toward(to, CameraPath.ease(t));

    public CameraTransition {
        Objects.requireNonNull(destination, "destination");
        Objects.requireNonNull(motion, "motion");
        if (durationMillis < 0) throw new IllegalArgumentException("Negative transition duration");
    }

    public CameraTransition(Pose destination, long durationMillis) {
        this(destination, durationMillis, SMOOTH);
    }

    public CameraTransition(Pose destination) {
        this(destination, 500);
    }

    @FunctionalInterface
    public interface Motion {
        /**
         * Returns the base camera pose at linear progress between zero and one.
         */
        Pose sample(Pose from, Pose to, double progress);
    }
}
