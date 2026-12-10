package dev.menucamera;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class MenuEntranceTest {

    @Test
    public void scalesAndFadesByCameraDistance() {
        var target = CameraPath.View.TITLE.pose;
        var far = MenuEntrance.from(new CameraPath.Pose(target.x(), target.y(), target.z() + 45, 0, 0, -90));
        Assertions.assertEquals(2.98f, far.scale(), 1e-6f);
        Assertions.assertEquals(0, far.alpha(), 0);

        var near = MenuEntrance.from(new CameraPath.Pose(target.x(), target.y(), target.z() + 20, 10, -5, -4));
        Assertions.assertTrue(near.scale() > 1 && near.scale() < far.scale());
        Assertions.assertTrue(near.alpha() > 0 && near.alpha() < 1);
        Assertions.assertEquals((target.yaw() - 10) * (near.scale() - 1) / 4, near.yaw(), 1e-6);
        Assertions.assertEquals((target.pitch() + 5) * (near.scale() - 1) / 4, near.pitch(), 1e-6);
        Assertions.assertEquals(4 * (near.scale() - 1) / 4, near.roll(), 1e-6);
    }

    @Test
    public void settlesExactlyAtTheTitlePose() {
        Assertions.assertEquals(MenuEntrance.IDENTITY, MenuEntrance.from(CameraPath.View.TITLE.pose));
        var target = CameraPath.View.TITLE.pose;
        Assertions.assertEquals(
            MenuEntrance.IDENTITY,
            MenuEntrance.from(new CameraPath.Pose(target.x(), target.y(), target.z() + .01, 21, -13, 0)));
    }

    @Test
    public void usesTheSymmetricHalfControlPointCurve() {
        var target = CameraPath.View.TITLE.pose;
        // Evaluate a known parameter on the (.5, 0, .5, 1) Bezier.
        double x = 3 * .875 * .875 * .125 * .5 + 3 * .875 * .125 * .125 * .5 + Math.pow(.125, 3);
        var entrance = MenuEntrance.from(
            new CameraPath.Pose(
                target.x(),
                target.y(),
                target.z() + (x - .05) * 100,
                target.yaw(),
                target.pitch(),
                target.roll()));
        double y = 3 * .875 * .125 * .125 + Math.pow(.125, 3);
        Assertions.assertEquals(1 + 4 * (y - .005), entrance.scale(), 1e-6);
        Assertions.assertEquals(1 - 3 * (y - .005), entrance.alpha(), 1e-6);
    }

    @Test
    public void preservesScreenCenterAndMouseHitTestingDuringRotation() {
        var entrance = new MenuEntrance(1.4f, .7f, 3, -2, 6);
        for (int[] size : new int[][] { { 640, 360 }, { 1280, 753 } }) {
            double cx = size[0] / 2.0, cy = size[1] / 2.0;
            double dx = 230 - cx, dy = 140 - cy;
            double yaw = Math.toRadians(3), pitch = Math.toRadians(-2), roll = Math.toRadians(6);
            double rx = Math.cos(yaw) * dx;
            double ry = Math.cos(pitch) * dy + Math.sin(pitch) * Math.sin(yaw) * dx;
            double x = cx + 1.4 * (Math.cos(roll) * rx - Math.sin(roll) * ry);
            double y = cy + 1.4 * (Math.sin(roll) * rx + Math.cos(roll) * ry);
            float[] mouse = entrance.mouse(x, y, size[0], size[1]);
            Assertions.assertEquals(230, mouse[0], 1e-4);
            Assertions.assertEquals(140, mouse[1], 1e-4);
        }
    }

    @Test
    public void blocksEarlyOpeningClicks() {
        Assertions.assertTrue(MenuEntrance.acceptsInput(-1));
        Assertions.assertFalse(MenuEntrance.acceptsInput(0));
        Assertions.assertFalse(MenuEntrance.acceptsInput(1400));
        Assertions.assertTrue(MenuEntrance.acceptsInput(1600));
        Assertions.assertTrue(MenuEntrance.acceptsInput(4000));
    }
}
