package dev.menucamera;

import java.lang.ref.WeakReference;
import java.util.Optional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import dev.menucamera.api.CameraTransition;
import dev.menucamera.api.MenuCameraApi;

public class MenuBackground {

    private static final ResourceLocation WAITING = new ResourceLocation("menu_camera", "textures/scene/waiting.png");
    private static final FrameClock CLOCK = new FrameClock();
    private static final CameraPath PATH = new CameraPath();
    private static final float FIELD_OF_VIEW = 50;
    private static final Runnable CARD = () -> BootCard.draw(openingElapsed(), FIELD_OF_VIEW);
    private static MenuEntrance entrance = MenuEntrance.IDENTITY;
    private static long sceneStart, openingStart;
    private static boolean started, opening, ready;
    private static CameraPath.Pose lastPose;
    private static WeakReference<GuiScreen> lastScreen = new WeakReference<>(null);

    private MenuBackground() {}

    public static boolean draw(GuiScreen screen, CameraPath.View builtin) {
        ready = false;
        if (screen == null) return false;
        CameraTransition route = builtin == CameraPath.View.TITLE && (!started || opening) ? builtin.transition()
            : MenuCameraApi.forScreen(screen)
                .orElse(builtin == null ? null : builtin.transition());
        if (route == null) {
            lastPose = null;
            return false;
        }
        return render(screen, screen.width, screen.height, route);
    }

    public static boolean drawTravel(int scaledWidth, int scaledHeight) {
        return render(null, scaledWidth, scaledHeight, CameraPath.View.TRAVEL.transition());
    }

    private static boolean render(GuiScreen screen, int width, int height, CameraTransition route) {
        ready = false;
        Minecraft mc = Minecraft.getMinecraft();
        if (width <= 0 || height <= 0 || mc.displayWidth <= 0 || mc.displayHeight <= 0 || !CaveScene.prepare())
            return false;
        if (!started) {
            if (screen instanceof GuiMainMenu) AnimatedTitle.prepare();
            sceneStart = CLOCK.advance(System.nanoTime(), false);
            started = true;
            opening = route == CameraPath.View.TITLE.transition();
            if (opening) openingStart = sceneStart;
            else BootCard.finish();
        }
        long now = CLOCK.advance(System.nanoTime(), opening || route == CameraPath.View.TRAVEL.transition());
        if (opening && (route != CameraPath.View.TITLE.transition()
            || now - openingStart >= CameraPath.OPENING_MILLIS * 1000000L)) {
            opening = false;
            BootCard.finish();
        }
        CameraPath.Pose camera = PATH.render(route, now);
        entrance = opening ? MenuEntrance.from(PATH.sample(route, now)) : MenuEntrance.IDENTITY;
        boolean travel = route == CameraPath.View.TRAVEL.transition();
        if (travel) {
            int w = Math.max(width, (int) Math.ceil(height * 16.0 / 9));
            int h = Math.max(height, (int) Math.ceil(width * 9.0 / 16));
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
            try {
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                GL11.glColor4f(1, 1, 1, 1);
                AnimatedTitle.texturedRect(WAITING, (width - w) / 2f, (height - h) / 2f, w, h, 0, 0, 1, 1);
            } finally {
                GL11.glPopAttrib();
            }
        }
        ready = CaveScene.draw(
            camera,
            FIELD_OF_VIEW,
            mc.displayWidth,
            mc.displayHeight,
            (now - sceneStart) / 1000000L,
            travel,
            opening ? CARD : null);
        lastPose = ready ? camera : null;
        if (lastScreen.get() != screen) lastScreen = new WeakReference<>(screen);
        return ready;
    }

    public static Optional<CameraPath.Pose> currentPose() {
        GuiScreen current = Minecraft.getMinecraft().currentScreen;
        return current == null || lastScreen.get() != current ? Optional.empty() : Optional.ofNullable(lastPose);
    }

    public static boolean active() {
        return ready;
    }

    public static void end() {
        ready = false;
    }

    public static long openingElapsed() {
        return opening ? (CLOCK.time() - openingStart) / 1000000L : -1;
    }

    public static MenuEntrance titleEntrance() {
        return entrance;
    }
}
