package dev.menucamera;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class CameraPathTest {

    @Test
    public void followsAndInterruptsRoutesWithoutJumping() {
        var path = new CameraPath();
        Assertions.assertEquals(CameraPath.ENTRANCE, path.sample(CameraPath.View.TITLE, 0));
        var title = path.sample(CameraPath.View.TITLE, 4_000_000_000L);
        Assertions.assertEquals(CameraPath.View.TITLE.pose, title);
        Assertions.assertEquals(title, path.sample(CameraPath.View.WORLDS, 4_000_000_000L));
        var midway = path.sample(CameraPath.View.WORLDS, 4_200_000_000L);
        Assertions.assertNotEquals(title, midway);
        Assertions.assertNotEquals(CameraPath.View.WORLDS.pose, midway);
        Assertions.assertEquals(midway, path.sample(CameraPath.View.SERVERS, 4_200_000_000L));
        Assertions.assertEquals(CameraPath.View.SERVERS.pose, path.sample(CameraPath.View.SERVERS, 5_000_000_000L));
        path.sample(CameraPath.View.TRAVEL, 5_000_000_000L);
        Assertions.assertEquals(CameraPath.View.TRAVEL.pose, path.sample(CameraPath.View.TRAVEL, 8_000_000_000L));
    }

    @Test
    public void openerUsesTheCinematicEasingCurve() {
        Assertions.assertEquals(.8668763854748924, CameraPath.bezier(.5, .2, .32, .2, 1), 1e-7);
    }

    @Test
    public void settledTitleCameraKeepsTheTimeDrivenSway() {
        var path = new CameraPath();
        path.render(CameraPath.View.TITLE, 0);
        var moving = path.render(CameraPath.View.TITLE, 4_000_000_000L);

        Assertions.assertEquals(CameraPath.View.TITLE.pose.x(), moving.x(), 0);
        Assertions.assertEquals(CameraPath.View.TITLE.pose.z(), moving.z(), 0);
        Assertions.assertTrue(moving.y() < CameraPath.View.TITLE.pose.y());
        Assertions.assertNotEquals(CameraPath.View.TITLE.pose.yaw(), moving.yaw(), 1e-6);
        Assertions.assertNotEquals(CameraPath.View.TITLE.pose.pitch(), moving.pitch(), 1e-6);
    }

    @Test
    public void switchingViewsPreservesTheVisibleSwayPose() {
        var path = new CameraPath();
        path.render(CameraPath.View.TITLE, 0);
        long now = 5_100_000_000L;
        var before = path.render(CameraPath.View.TITLE, now);
        Assertions.assertEquals(before, path.render(CameraPath.View.OPTIONS, now));
        now += 150_000_000L;
        before = path.render(CameraPath.View.OPTIONS, now);
        Assertions.assertEquals(before, path.render(CameraPath.View.SERVERS, now));
    }

    @Test
    public void animationSamplingIsIndependentOfFrameRate() {
        var slow = new CameraPath();
        var fast = new CameraPath();
        slow.render(CameraPath.View.TITLE, 0);
        fast.render(CameraPath.View.TITLE, 0);
        for (long now = 16_666_667; now < 5_000_000_000L; now += 16_666_667) {
            fast.render(CameraPath.View.TITLE, now);
        }
        Assertions.assertEquals(
            slow.render(CameraPath.View.TITLE, 5_000_000_000L),
            fast.render(CameraPath.View.TITLE, 5_000_000_000L));
    }
}
