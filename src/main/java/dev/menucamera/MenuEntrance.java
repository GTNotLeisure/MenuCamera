package dev.menucamera;

import org.lwjgl.opengl.GL11;

public final class MenuEntrance {

    public static final MenuEntrance IDENTITY = new MenuEntrance(1, 1, 0, 0, 0);
    private final float scale, alpha, yaw, pitch, roll;

    public MenuEntrance(float scale, float alpha, float yaw, float pitch, float roll) {
        this.scale = scale;
        this.alpha = alpha;
        this.yaw = yaw;
        this.pitch = pitch;
        this.roll = roll;
    }

    public float scale() {
        return scale;
    }

    public float alpha() {
        return alpha;
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    public float roll() {
        return roll;
    }

    public static MenuEntrance from(CameraPath.Pose camera) {
        CameraPath.Pose target = CameraPath.View.TITLE.pose;
        double x = target.x() - camera.x(), y = target.y() - camera.y(), z = target.z() - camera.z();
        double distance = Math.sqrt(x * x + y * y + z * z);
        float amount = (float) Math.max(0, CameraPath.bezier(Math.min(1, distance / 100 + .05), .5, 0, .5, 1) - .005);
        if (amount == 0) return IDENTITY;
        return new MenuEntrance(
            1 + 4 * amount,
            Math.max(1 - 3 * amount, 0),
            (float) (target.yaw() - camera.yaw()) * amount,
            (float) (target.pitch() - camera.pitch()) * amount,
            (float) (target.roll() - camera.roll()) * amount);
    }

    public static boolean acceptsInput(long elapsed) {
        return elapsed < 0 || Math.exp(elapsed / 1000.0 - 4) * 10 - .2 >= .6;
    }

    public void apply(int width, int height) {
        GL11.glTranslatef(width / 2f, height / 2f, 0);
        GL11.glScalef(scale, scale, 1);
        GL11.glRotatef(roll, 0, 0, 1);
        GL11.glRotatef(pitch, 1, 0, 0);
        GL11.glRotatef(yaw, 0, 1, 0);
        GL11.glTranslatef(-width / 2f, -height / 2f, 0);
    }

    public float[] mouse(double x, double y, int width, int height) {
        // Invert the upper-left 2x2 of the same centered, orthographic GUI transform.
        double a = Math.toRadians(roll), b = Math.toRadians(pitch), c = Math.toRadians(yaw);
        double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
        double cc = Math.cos(c), sc = Math.sin(c);
        double xx = ca * cc - sa * sb * sc, xy = -sa * cb;
        double yx = sa * cc + ca * sb * sc, yy = ca * cb;
        double dx = (x - width / 2f) / scale, dy = (y - height / 2f) / scale;
        double det = xx * yy - xy * yx;
        return new float[] { (float) (width / 2f + (yy * dx - xy * dy) / det),
            (float) (height / 2f + (xx * dy - yx * dx) / det) };
    }
}
