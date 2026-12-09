package dev.menucamera;

import org.joml.Matrix4f;
import org.joml.Vector2f;

public record MenuEntrance(float scale, float alpha, float yaw, float pitch, float roll) {
    public static final MenuEntrance IDENTITY = new MenuEntrance(1, 1, 0, 0, 0);

    public static MenuEntrance from(CameraPath.Pose camera) {
        var target = CameraPath.View.TITLE.pose;
        double x = target.x() - camera.x();
        double y = target.y() - camera.y();
        double z = target.z() - camera.z();
        double distance = Math.sqrt(x * x + y * y + z * z);
        float amount = (float) Math.max(0, CameraPath.bezier(Math.min(1, distance / 100 + .05), .5, 0, .5, 1) - .005);
        if (amount == 0) return IDENTITY;
        return new MenuEntrance(1 + 4 * amount, Math.max(1 - 3 * amount, 0),
                (float) (target.yaw() - camera.yaw()) * amount,
                (float) (target.pitch() - camera.pitch()) * amount,
                (float) (target.roll() - camera.roll()) * amount);
    }

    public static boolean acceptsInput(long elapsed) {
        return elapsed < 0 || Math.exp(elapsed / 1000.0 - 4) * 10 - .2 >= .6;
    }

    public Matrix4f matrix(int width, int height) {
        return new Matrix4f().translate(width / 2f, height / 2f, 0)
                .scale(scale, scale, 1)
                .rotateZ((float) Math.toRadians(roll))
                .rotateX((float) Math.toRadians(pitch))
                .rotateY((float) Math.toRadians(yaw))
                .translate(-width / 2f, -height / 2f, 0);
    }

    public Vector2f mouse(double x, double y, int width, int height) {
        return mouse(x, y, matrix(width, height));
    }

    public Vector2f mouse(double x, double y, Matrix4f transform) {
        double relativeX = x - transform.m30();
        double relativeY = y - transform.m31();
        double determinant = transform.m00() * transform.m11() - transform.m10() * transform.m01();
        // Invert the projected GUI plane, whose transformed vertices can have nonzero z.
        return new Vector2f((float) ((transform.m11() * relativeX - transform.m10() * relativeY) / determinant),
                (float) ((transform.m00() * relativeY - transform.m01() * relativeX) / determinant));
    }
}
