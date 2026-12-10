package dev.menucamera;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;

import org.junit.jupiter.api.Test;

import dev.menucamera.CameraPath.Pose;
import dev.menucamera.CameraPath.View;
import dev.menucamera.api.CameraTransition;
import dev.menucamera.api.MenuCameraApi;

public class ThirdPartyCameraTest {

    private final Pose desk = new Pose(19, 12, 10, 170, -5, 0);
    private final Pose shelf = new Pose(29, 14, 20, -170, -10, 2);

    @Test
    public void multipleConsumersAtTheSameTimeSampleMotionOnce() {
        int[] calls = { 0 };
        var route = new CameraTransition(shelf, 500, (from, to, t) -> {
            calls[0]++;
            return from.toward(to, t);
        });
        var path = new CameraPath();
        path.sample(route, 0);
        path.render(route, 200_000_000L);
        var base = path.sample(route, 200_000_000L);
        assertEquals(base, path.sample(View.OPTIONS, 200_000_000L));
        assertEquals(1, calls[0]);
    }

    @Test
    public void midFlightFailureContinuesFromTheLastGoodPose() {
        var path = new CameraPath();
        var lastGood = new Pose(25, 40, 16, 179, 12, 0);
        var route = new CameraTransition(shelf, 1000, (from, to, t) -> t < .5 ? lastGood : null);
        path.sample(route, 0);
        assertEquals(lastGood, path.sample(route, 490_000_000L));
        assertEquals(lastGood, path.sample(route, 500_000_000L));
        assertTrue(
            path.sample(route, 750_000_000L)
                .y() < lastGood.y());
        assertEquals(shelf, path.sample(route, 1_000_000_000L));
    }

    @Test
    public void smoothRoutesCrossTheAngleSeamAndCanBeInterrupted() {
        var path = new CameraPath();
        path.sample(new CameraTransition(desk, 0), 0);
        var route = new CameraTransition(shelf);
        assertEquals(desk, path.sample(route, 0));
        var middle = path.sample(route, 250_000_000L);
        assertTrue(middle.yaw() > 180 && middle.yaw() < 190);
        assertTrue(middle.x() > 24 && middle.x() < 29);
        assertEquals(middle, path.sample(View.OPTIONS, 250_000_000L));
        assertEquals(View.OPTIONS.pose, path.sample(View.OPTIONS, 750_000_000L));
    }

    @Test
    public void customMotionGetsLinearTimeAndPinsBothEnds() {
        var path = new CameraPath();
        path.sample(new CameraTransition(desk, 0), 0);
        var arc = new CameraTransition(shelf, 1000, (start, end, t) -> {
            assertEquals(desk, start);
            assertEquals(shelf, end);
            assertEquals(.5, t, 0);
            return new Pose(24, 30, 15, 180, 0, 10);
        });
        assertEquals(desk, path.sample(arc, 0));
        assertEquals(
            30,
            path.sample(arc, 500_000_000L)
                .y(),
            0);
        assertEquals(shelf, path.sample(arc, 1_000_000_000L));
    }

    @Test
    public void brokenMotionFallsBackOnceAndStillReachesItsDestination() {
        var path = new CameraPath();
        path.sample(new CameraTransition(desk, 0), 0);
        int[] calls = { 0 };
        var route = new CameraTransition(shelf, 500, (from, to, t) -> {
            calls[0]++;
            return null;
        });
        path.sample(route, 0);
        assertEquals(CameraTransition.SMOOTH.sample(desk, shelf, .5), path.sample(route, 250_000_000L));
        path.sample(route, 400_000_000L);
        assertEquals(1, calls[0]);
        assertEquals(shelf, path.sample(route, 500_000_000L));
    }

    @Test
    public void rejectsInvalidDestinationsAndDurationsBeforeRendering() {
        assertThrows(IllegalArgumentException.class, () -> new Pose(0, 0, 0, Double.NaN, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CameraTransition(desk, -1));
        assertThrows(NullPointerException.class, () -> new CameraTransition(null));
    }

    @Test
    public void closestScreenRegistrationWinsAndHandlesCanBeClosedTwice() {
        var a = new CameraTransition(desk);
        var b = new CameraTransition(shelf);
        try (var parent = MenuCameraApi.register(GuiScreen.class, a)) {
            assertSame(
                a,
                MenuCameraApi.forScreenType(GuiMainMenu.class)
                    .get());
            var child = MenuCameraApi.register(GuiMainMenu.class, b);
            assertSame(
                b,
                MenuCameraApi.forScreenType(GuiMainMenu.class)
                    .get());
            assertThrows(IllegalStateException.class, () -> MenuCameraApi.register(GuiMainMenu.class, a));
            child.close();
            try (var replacement = MenuCameraApi.register(GuiMainMenu.class, b)) {
                child.close();
                assertSame(
                    b,
                    MenuCameraApi.forScreenType(GuiMainMenu.class)
                        .get());
            }
            assertSame(
                a,
                MenuCameraApi.forScreenType(GuiMainMenu.class)
                    .get());
        }
        assertFalse(
            MenuCameraApi.forScreenType(GuiMainMenu.class)
                .isPresent());
    }
}
