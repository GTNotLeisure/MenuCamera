package dev.menucamera;

public final class CameraPath {
    static final Pose ENTRANCE = View.TRAVEL.pose;
    static final long OPENING_MILLIS = 4000;
    private static final Pose TRANSFER = new Pose(20, 12.8, 44, 8, -5, -10);
    private View target;
    private Pose start;
    private long changedAt;
    private boolean opening;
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

    private static double cubicSegment(double start, double end, double startDerivative,
                                       double endDerivative, double t) {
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
    private static double ease(double x) {
        if (x <= 0 || x >= 1) return x;
        return bezier(x, .2, .32, .2, 1);
    }

    private static double cubic(double t, double a, double b) {
        double u = 1 - t;
        return 3 * u * u * t * a + 3 * u * t * t * b + t * t * t;
    }

    public Pose sample(View next, long now) {
        if (next != target) {
            start = target == null ? ENTRANCE : current(now);
            opening = target == null && next == View.TITLE;
            target = next;
            changedAt = now;
            if (swayStarted == Long.MIN_VALUE) swayStarted = now;
        }
        return current(now);
    }

    /** Applies the continuous production sway to the screen-transition camera. */
    public Pose render(View next, long now) {
        Pose base = sample(next, now);
        double seconds = Math.max(0, now - swayStarted) / 1_000_000_000.0;
        double t = seconds * 1000.0 / 3000.0;
        double fade = 1 - (1 - t * t) * Math.exp(-.5 * t * t);
        double amount = fade * (1 - Math.min(1, Math.abs(base.z - View.TITLE.pose.z) / 30));
        double height = -(1 - amount) * amount + Math.cos(2 * t) * amount / 5;
        return new Pose(base.x, base.y - height,
                base.z, base.yaw + Math.cos(t) * amount, base.pitch + Math.sin(t) * amount,
                base.roll - Math.sin(t) * amount);
    }

    private Pose current(long now) {
        double elapsed = Math.max(0, now - changedAt) / 1_000_000.0;
        if (opening) {
            // One continuous path through the measured transfer pose.
            double t = ease(Math.min(1, elapsed / OPENING_MILLIS));
            if (t >= 1) return target.pose;
            Pose a = start, b = TRANSFER, c = target.pose;
            return new Pose(spline(a.x, b.x, c.x, t), spline(a.y, b.y, c.y, t), spline(a.z, b.z, c.z, t),
                    spline(a.yaw, b.yaw, c.yaw, t), spline(a.pitch, b.pitch, c.pitch, t), spline(a.roll, b.roll, c.roll, t));
        }
        return start.toward(target.pose, ease(Math.min(1, elapsed / target.duration)));
    }

    public enum View {
        TITLE(new Pose(31, 13, 6, 21, -13, 0)), OPTIONS(new Pose(23, 13, 15, -10, -13, 0)),
        WORLDS(new Pose(23, 13, 15, -38, -13, 0)), SERVERS(new Pose(23, 13, 15, -31, -13, 0)),
        DIRECT_CONNECT(new Pose(23, 13, 15, -27, -13, 0)), DISCONNECTED(DIRECT_CONNECT.pose, 3000),
        TRAVEL(new Pose(17, 13, 82, 0, 0, -90), 3000);
        final Pose pose;
        final long duration;

        View(Pose pose) {
            this(pose, 500);
        }

        View(Pose pose, long duration) {
            this.pose = pose;
            this.duration = duration;
        }
    }

    public record Pose(double x, double y, double z, double yaw, double pitch, double roll) {
        Pose toward(Pose end, double t) {
            if (t <= 0) return this;
            if (t >= 1) return end;
            return new Pose(x + (end.x - x) * t, y + (end.y - y) * t, z + (end.z - z) * t,
                    yaw + (end.yaw - yaw) * t, pitch + (end.pitch - pitch) * t, roll + (end.roll - roll) * t);
        }
    }
}
