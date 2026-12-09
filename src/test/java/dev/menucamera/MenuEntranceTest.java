package dev.menucamera;

import org.joml.Vector3f;
import org.junit.Assert;
import org.junit.Test;

public class MenuEntranceTest {
    @Test
    public void scalesAndFadesByCameraDistance() {
        var target = CameraPath.View.TITLE.pose;
        var far = MenuEntrance.from(new CameraPath.Pose(target.x(), target.y(), target.z() + 45, 0, 0, -90));
        Assert.assertEquals(2.98f, far.scale(), 1e-6f);
        Assert.assertEquals(0, far.alpha(), 0);

        var near = MenuEntrance.from(new CameraPath.Pose(target.x(), target.y(), target.z() + 20, 10, -5, -4));
        Assert.assertTrue(near.scale() > 1 && near.scale() < far.scale());
        Assert.assertTrue(near.alpha() > 0 && near.alpha() < 1);
        Assert.assertEquals((target.yaw() - 10) * (near.scale() - 1) / 4, near.yaw(), 1e-6);
        Assert.assertEquals((target.pitch() + 5) * (near.scale() - 1) / 4, near.pitch(), 1e-6);
        Assert.assertEquals(4 * (near.scale() - 1) / 4, near.roll(), 1e-6);
    }

    @Test
    public void settlesExactlyAtTheTitlePose() {
        Assert.assertEquals(MenuEntrance.IDENTITY, MenuEntrance.from(CameraPath.View.TITLE.pose));
        var target = CameraPath.View.TITLE.pose;
        Assert.assertEquals(MenuEntrance.IDENTITY,
                MenuEntrance.from(new CameraPath.Pose(target.x(), target.y(), target.z() + .01, 21, -13, 0)));
    }

    @Test
    public void usesTheSymmetricHalfControlPointCurve() {
        var target = CameraPath.View.TITLE.pose;
        // Evaluate a known parameter on the (.5, 0, .5, 1) Bezier.
        double x = 3 * .875 * .875 * .125 * .5 + 3 * .875 * .125 * .125 * .5 + Math.pow(.125, 3);
        var entrance = MenuEntrance.from(new CameraPath.Pose(target.x(), target.y(), target.z() + (x - .05) * 100,
                target.yaw(), target.pitch(), target.roll()));
        double y = 3 * .875 * .125 * .125 + Math.pow(.125, 3);
        Assert.assertEquals(1 + 4 * (y - .005), entrance.scale(), 1e-6);
        Assert.assertEquals(1 - 3 * (y - .005), entrance.alpha(), 1e-6);
    }

    @Test
    public void preservesScreenCenterAndMouseHitTestingDuringRotation() {
        var entrance = new MenuEntrance(1.4f, .7f, 3, -2, 6);
        for (int[] size : new int[][]{{640, 360}, {1280, 753}}) {
            var matrix = entrance.matrix(size[0], size[1]);
            var center = matrix.transformPosition(new Vector3f(size[0] / 2f, size[1] / 2f, 0));
            Assert.assertEquals(size[0] / 2f, center.x, 1e-4f);
            Assert.assertEquals(size[1] / 2f, center.y, 1e-4f);
            var rendered = matrix.transformPosition(new Vector3f(230, 140, 0));
            Assert.assertTrue(rendered.distance(230, 140, 0) > 1);
            var mouse = entrance.mouse(rendered.x, rendered.y, size[0], size[1]);
            Assert.assertEquals(230, mouse.x, 1e-4f);
            Assert.assertEquals(140, mouse.y, 1e-4f);
        }
    }

    @Test
    public void blocksEarlyOpeningClicks() {
        Assert.assertTrue(MenuEntrance.acceptsInput(-1));
        Assert.assertFalse(MenuEntrance.acceptsInput(0));
        Assert.assertFalse(MenuEntrance.acceptsInput(1400));
        Assert.assertTrue(MenuEntrance.acceptsInput(1600));
        Assert.assertTrue(MenuEntrance.acceptsInput(4000));
    }
}
