package dev.menucamera;

final class FrameClock {

    private static final long MAX_CINEMATIC_STEP = 50_000_000L;
    private long lastFrame = Long.MIN_VALUE;
    private long time;

    long advance(long now, boolean cinematic) {
        if (lastFrame == Long.MIN_VALUE) {
            time = now;
        } else {
            long delta = now - lastFrame;
            time += cinematic ? Math.min(delta, MAX_CINEMATIC_STEP) : delta;
        }
        lastFrame = now;
        return time;
    }

    long time() {
        return time;
    }
}
