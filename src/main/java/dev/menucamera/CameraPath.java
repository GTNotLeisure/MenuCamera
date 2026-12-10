package dev.menucamera;

import java.util.Objects;

import org.apache.logging.log4j.LogManager;

import dev.menucamera.api.CameraTransition;

public class CameraPath {

    // Start just inside the baked tunnel mouth so its walls frame the departing splash.
    static final Pose ENTRANCE = new Pose(17, 13, 69.7, 0, 0, -90);
    static final long OPENING_MILLIS = 4000;
    private static final Pose TRANSFER = new Pose(20, 12.8, 44, 8, -5, -10);
    private CameraTransition target;
    private Pose start;
    private long changedAt;
    private boolean opening;
    private boolean motionFailed;
    private double fallbackProgress;
    private Pose sampledPose;
    private long sampledAt;
    private long swayStarted = Long.MIN_VALUE;

    private static double spline(double a, double b, double c, double progress) {
        if (progress <= 0) return a;
        if (progress >= 1) return c;
        double d0 = b - a;
        double d1 = c - b;
        // Natural-cubic first derivatives for three equally spaced knots.
        double m0 = 1.25 * d0 - .25 * d1;
        double m1 = .5 * (d0 + d1);
        double m2 = 1.25 * d1 - .25 * d0;
        if (progress < .5) {
            return cubicSegment(a, b, m0, m1, progress * 2);
        }
        return cubicSegment(b, c, m1, m2, (progress - .5) * 2);
    }

    private static double cubicSegment(double start, double end, double startDerivative, double endDerivative,
        double t) {
        double c0 = start;
        double c1 = startDerivative;
        double c2 = 3 * (end - start) - 2 * startDerivative - endDerivative;
        double c3 = 2 * (start - end) + startDerivative + endDerivative;
        return ((c3 * t + c2) * t + c1) * t + c0;
    }

    static double bezier(double x, double x1, double y1, double x2, double y2) {
        if (x <= 0 || x >= 1) return x;
        double lo = 0, hi = 1;
        for (int i = 0; i < 24; i++) {
            double t = (lo + hi) * .5;
            if (cubic(t, x1, x2) < x) lo = t;
            else hi = t;
        }
        return cubic((lo + hi) * .5, y1, y2);
    }

    // Invert the x coordinate of the cubic Bezier before evaluating its y.
    public static double ease(double x) {
        if (x <= 0 || x >= 1) return x;
        return bezier(x, .2, .32, .2, 1);
    }

    private static double cubic(double t, double a, double b) {
        double u = 1 - t;
        return 3 * u * u * t * a + 3 * u * t * t * b + t * t * t;
    }

    public Pose sample(View next, long now) {
        return sample(next.transition, now);
    }

    public Pose sample(CameraTransition next, long now) {
        Objects.requireNonNull(next, "next");
        if (next != target && !next.equals(target)) {
            opening = target == null && next == View.TITLE.transition;
            start = target == null ? (opening ? ENTRANCE : View.TRAVEL.pose) : sampleCurrent(now);
            motionFailed = false;
            fallbackProgress = 0;
            sampledPose = null;
            target = next;
            changedAt = now;
            if (swayStarted == Long.MIN_VALUE) swayStarted = now;
        }
        return sampleCurrent(now);
    }

    private Pose sampleCurrent(long now) {
        if (sampledPose == null || sampledAt != now) {
            sampledPose = current(now);
            sampledAt = now;
        }
        return sampledPose;
    }

    /**
     * Applies the continuous production sway to the screen-transition camera.
     */
    public Pose render(View next, long now) {
        return render(next.transition, now);
    }

    public Pose render(CameraTransition next, long now) {
        Pose base = sample(next, now);
        double proximity = 1 - Math.min(1, Math.abs(base.z - View.TITLE.pose.z) / 30);
        if (proximity == 0) return base;
        double seconds = Math.max(0, now - swayStarted) / 1_000_000_000.0;
        double t = seconds * 1000.0 / 3000.0;
        double fade = 1 - (1 - t * t) * Math.exp(-.5 * t * t);
        double amount = fade * proximity;
        double height = -(1 - amount) * amount + Math.cos(2 * t) * amount / 5;
        return new Pose(
            base.x,
            base.y - height,
            base.z,
            base.yaw + Math.cos(t) * amount,
            base.pitch + Math.sin(t) * amount,
            base.roll - Math.sin(t) * amount);
    }

    private Pose current(long now) {
        double elapsed = Math.max(0, now - changedAt) / 1_000_000.0;
        if (opening) {
            // One continuous path through the measured transfer pose.
            double t = ease(Math.min(1, elapsed / OPENING_MILLIS));
            if (t >= 1) return target.destination();
            Pose a = start, b = TRANSFER, c = target.destination();
            return new Pose(
                spline(a.x, b.x, c.x, t),
                spline(a.y, b.y, c.y, t),
                spline(a.z, b.z, c.z, t),
                spline(a.yaw, b.yaw, c.yaw, t),
                spline(a.pitch, b.pitch, c.pitch, t),
                spline(a.roll, b.roll, c.roll, t));
        }
        if (elapsed >= target.durationMillis()) return target.destination();
        if (elapsed == 0) return start;
        double progress = elapsed / target.durationMillis();
        if (!motionFailed) {
            try {
                return Objects.requireNonNull(
                    target.motion()
                        .sample(start, target.destination(), progress),
                    "Camera motion returned a null pose");
            } catch (RuntimeException failure) {
                motionFailed = true;
                if (sampledPose != null && sampledAt > changedAt) {
                    start = sampledPose;
                    fallbackProgress = progress;
                }
                LogManager.getLogger("MenuCamera")
                    .warn("Using default interpolation after a camera motion failed", failure);
            }
        }
        return CameraTransition.SMOOTH
            .sample(start, target.destination(), (progress - fallbackProgress) / (1 - fallbackProgress));
    }

    private static Pose travel(Pose from, Pose to, double progress) {
        Pose pose = from.toward(to, ease(progress));
        if (from.z >= TRANSFER.z || progress <= 0 || progress >= 1) return pose;
        // Join the exit tunnel axis before the passage narrows at the transfer pose.
        double slope = (to.x - TRANSFER.x) / (to.z - TRANSFER.z);
        double offset = from.x - (TRANSFER.x + slope * (from.z - TRANSFER.z));
        double remaining = Math.max(0, (TRANSFER.z - pose.z) / (TRANSFER.z - from.z));
        double blend = remaining * remaining * (3 - 2 * remaining);
        double x = TRANSFER.x + slope * (pose.z - TRANSFER.z) + offset * blend;
        return new Pose(x, pose.y, pose.z, pose.yaw, pose.pitch, pose.roll);
    }

    public enum View {

        TITLE(new Pose(31, 13, 6, 21, -13, 0)),
        OPTIONS(new Pose(23, 13, 15, -10, -13, 0)),
        MOD_LIST(new Pose(23, 13, 15, -19, -13, 0)),
        VIDEO(new Pose(23, 13, 15, -1, -13, 0)),
        CREDITS(new Pose(23, 13, 15, 8, -13, 0)),
        WORLDS(new Pose(23, 13, 15, -38, -13, 0)),
        SERVERS(new Pose(23, 13, 15, -31, -13, 0)),
        DIRECT_CONNECT(new Pose(23, 13, 15, -27, -13, 0)),
        DISCONNECTED(DIRECT_CONNECT.pose, 3000),
        TRAVEL(new Pose(17, 13, 82, 0, 0, -90), 3000, CameraPath::travel);

        final Pose pose;
        private final CameraTransition transition;

        View(Pose pose) {
            this(pose, 500);
        }

        View(Pose pose, long duration) {
            this(pose, duration, CameraTransition.SMOOTH);
        }

        View(Pose pose, long duration, CameraTransition.Motion motion) {
            this.pose = pose;
            this.transition = new CameraTransition(pose, duration, motion);
        }

        public CameraTransition transition() {
            return transition;
        }
    }

    public static class Pose {

        private final double x, y, z, yaw, pitch, roll;

        public Pose(double x, double y, double z, double yaw, double pitch, double roll) {
            if (!(Double.isFinite(x) && Double.isFinite(
                y) && Double.isFinite(z) && Double.isFinite(yaw) && Double.isFinite(pitch) && Double.isFinite(roll))) {
                throw new IllegalArgumentException("Camera coordinates and angles must be finite");
            }
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.roll = roll;
        }

        public double x() {
            return x;
        }

        public double y() {
            return y;
        }

        public double z() {
            return z;
        }

        public double yaw() {
            return yaw;
        }

        public double pitch() {
            return pitch;
        }

        public double roll() {
            return roll;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Pose that)) return false;
            return Double.compare(x, that.x) == 0 && Double.compare(y, that.y) == 0
                && Double.compare(z, that.z) == 0
                && Double.compare(yaw, that.yaw) == 0
                && Double.compare(pitch, that.pitch) == 0
                && Double.compare(roll, that.roll) == 0;
        }

        @Override
        public int hashCode() {
            return Objects.hash(x, y, z, yaw, pitch, roll);
        }

        public Pose toward(Pose end, double t) {
            if (t <= 0) return this;
            if (t >= 1) return end;
            return new Pose(
                x + (end.x - x) * t,
                y + (end.y - y) * t,
                z + (end.z - z) * t,
                yaw + angleDelta(yaw, end.yaw) * t,
                pitch + angleDelta(pitch, end.pitch) * t,
                roll + angleDelta(roll, end.roll) * t);
        }

        private static double angleDelta(double from, double to) {
            return Math.IEEEremainder(to - from, 360);
        }
    }
}
