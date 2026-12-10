package dev.menucamera;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.logging.LogUtils;
import dev.menucamera.api.CameraTransition;
import dev.menucamera.api.MenuCameraApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.EditServerScreen;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.LanguageSelectScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.OptionsSubScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public final class MenuBackground {
    static final float FOV = 50;
    private static final ResourceLocation STONE = new ResourceLocation("minecraft", "block/stone");
    private static final ResourceLocation WAITING = new ResourceLocation("menu_camera", "textures/scene/waiting.png");
    private static final FrameClock CLOCK = new FrameClock();
    private static CameraPath path = new CameraPath();
    private static VertexBuffer geometry;
    private static CaveEntities entities;
    private static MenuLava lava;
    private static Object atlasGeneration;
    private static BootCard bootCard;
    private static CompletableFuture<?> initialReload;
    private static boolean openingPlayed;
    private static long openingStarted;
    private static long sceneStarted;
    private static int windowWidth, windowHeight;
    private static final Matrix4f projection = new Matrix4f();
    private static final Matrix4f view = new Matrix4f();
    private static boolean ready;
    private static boolean showingTerrain;
    private static MenuEntrance entrance = MenuEntrance.IDENTITY;
    private static CameraTransition previous = CameraPath.View.TITLE.transition();
    private static CameraPath.Pose lastPose;
    private static WeakReference<Screen> lastScreen = new WeakReference<>(null);

    public static Optional<CameraPath.Pose> currentPose() {
        var mc = Minecraft.getInstance();
        if (lastPose == null || mc.screen == null || lastScreen.get() != mc.screen
                || (mc.getOverlay() != null && bootCard == null)) return Optional.empty();
        return Optional.of(lastPose);
    }

    public static boolean active() {
        return ready;
    }

    public static boolean showingTerrain() {
        return showingTerrain;
    }

    public static void observeInitialReload(CompletableFuture<?> reload) {
        initialReload = reload;
    }

    public static boolean canStartOpening() {
        return !openingPlayed && initialReload != null && initialReload.isDone()
                && !initialReload.isCompletedExceptionally();
    }

    public static boolean usesScene(Minecraft mc) {
        return geometry != null && route(mc.screen, mc) != null
                && (mc.getOverlay() == null || bootCard != null);
    }

    private static CameraTransition route(Screen screen, Minecraft mc) {
        if (screen instanceof ReceivingLevelScreen) return CameraPath.View.TRAVEL.transition();
        if (mc.level != null || screen == null) return null;
        if (bootCard != null && screen instanceof TitleScreen && openingElapsed() < CameraPath.OPENING_MILLIS)
            return CameraPath.View.TITLE.transition();
        var registered = MenuCameraApi.forScreen(screen);
        if (registered.isPresent()) return registered.get();
        if (screen instanceof TitleScreen) return CameraPath.View.TITLE.transition();
        if (screen instanceof LevelLoadingScreen || screen instanceof ConnectScreen || screen instanceof ProgressScreen)
            return CameraPath.View.TRAVEL.transition();
        if (screen instanceof GenericDirtMessageScreen) return CameraPath.View.TRAVEL.transition();
        if (screen instanceof SelectWorldScreen || screen instanceof EditWorldScreen || screen instanceof CreateWorldScreen)
            return CameraPath.View.WORLDS.transition();
        if (screen instanceof DisconnectedScreen) return CameraPath.View.DISCONNECTED.transition();
        if (screen instanceof DirectJoinServerScreen) return CameraPath.View.DIRECT_CONNECT.transition();
        if (screen instanceof JoinMultiplayerScreen || screen instanceof SafetyScreen || screen instanceof EditServerScreen)
            return CameraPath.View.SERVERS.transition();
        if (screen instanceof OptionsScreen || screen instanceof OptionsSubScreen || screen instanceof LanguageSelectScreen
                || screen instanceof PackSelectionScreen) return CameraPath.View.OPTIONS.transition();
        if (screen instanceof ConfirmScreen) return previous;
        return null;
    }

    public static void begin(Screen screen, GuiGraphics graphics) {
        ready = false;
        lastPose = null;
        var mc = Minecraft.getInstance();
        showingTerrain = screen instanceof ReceivingLevelScreen && mc.player != null && mc.level != null
                && mc.getCameraEntity() != null && mc.levelRenderer.isChunkCompiled(mc.player.blockPosition());
        if (showingTerrain) return;
        if (mc.getOverlay() != null && bootCard == null) return;
        var target = route(screen, mc);
        if (target == null) return;
        prepare(mc);
        if (geometry == null) return;
        previous = target;
        boolean travelling = target == CameraPath.View.TRAVEL.transition();
        long now = CLOCK.advance(System.nanoTime(), travelling || bootCard != null);
        if (sceneStarted == 0) sceneStarted = now;
        var camera = path.render(target, now);
        if (bootCard != null && target == CameraPath.View.TITLE.transition()) {
            entrance = MenuEntrance.from(path.sample(target, now));
        } else {
            entrance = MenuEntrance.IDENTITY;
        }
        graphics.flush();
        var main = mc.getMainRenderTarget();
        if (main.width <= 0 || main.height <= 0) return;
        if (windowWidth != main.width || windowHeight != main.height) {
            windowWidth = main.width;
            windowHeight = main.height;
            projection.setPerspective(rad(FOV), (float) windowWidth / windowHeight, .05f, 256f);
        }
        if (travelling) {
            RenderSystem.disableDepthTest();
            // Anchor the waiting image behind the cave exit, filling any window aspect ratio.
            int width = Math.max(screen.width, (int) Math.ceil(screen.height * 16.0 / 9));
            int height = Math.max(screen.height, (int) Math.ceil(screen.width * 9.0 / 16));
            graphics.setColor(1, 1, 1, 1);
            graphics.blit(WAITING, (screen.width - width) / 2, (screen.height - height) / 2,
                    width, height, 0, 0, 1920, 1080, 1920, 1080);
            graphics.flush();
        }
        if (mc.level == null && lava != null) lava.tick(now);
        renderCave(camera, (now - sceneStarted) / 1_000_000L, travelling);
        ready = true;
        lastPose = camera;
        if (lastScreen.get() != screen) lastScreen = new WeakReference<>(screen);
    }

    public static boolean startOpening(Minecraft mc, GuiGraphics graphics) {
        var main = mc.getMainRenderTarget();
        if (main.width <= 0 || main.height <= 0) return false;
        graphics.flush();
        prepare(mc);
        if (geometry == null) return false;
        try {
            AnimatedTitle.prepare(mc);
        } catch (IOException failure) {
            LogUtils.getLogger().error("Menu Camera could not load animated title", failure);
        }
        bootCard = new BootCard(main.width, main.height, viewOf(CameraPath.ENTRANCE, view));
        openingPlayed = true;
        openingStarted = CLOCK.advance(System.nanoTime(), false);
        sceneStarted = openingStarted;
        path = new CameraPath();
        path.sample(CameraPath.View.TITLE, openingStarted);
        return true;
    }

    public static long openingElapsed() {
        return bootCard == null ? -1 : (CLOCK.time() - openingStarted) / 1_000_000L;
    }

    public static MenuEntrance titleEntrance() {
        return entrance;
    }

    public static boolean drawOpening(TitleScreen title, GuiGraphics graphics, int x, int y, float delta) {
        if (CLOCK.time() - openingStarted >= CameraPath.OPENING_MILLIS * 1_000_000L
                && Minecraft.getInstance().getOverlay() == null) return false;
        begin(title, graphics);
        boolean drawn = ready;
        if (drawn && entrance.alpha() > 0) title.render(graphics, x, y, delta);
        end();
        return drawn;
    }

    public static void finishOpening() {
        entrance = MenuEntrance.IDENTITY;
        if (bootCard != null) {
            bootCard.close();
            bootCard = null;
        }
    }

    private static void prepare(Minecraft mc) {
        var sprite = mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(STONE);
        if (atlasGeneration != sprite) {
            if (geometry != null) geometry.close();
            if (entities != null) entities.close();
            if (lava != null) lava.close();
            lava = null;
            atlasGeneration = sprite;
            geometry = null;
            entities = null;
            try {
                var blocks = CaveBlockView.load();
                geometry = CaveMesh.load(mc, blocks);
                entities = CaveEntities.load(mc, blocks);
                lava = new MenuLava(mc);
            } catch (Exception failure) {
                LogUtils.getLogger().error("Menu Camera could not load cave", failure);
            }
        }
    }

    private static void renderCave(CameraPath.Pose camera, long elapsedMillis, boolean preserveBackdrop) {
        viewOf(camera, view);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.clearColor(.055f, .065f, .085f, 1f);
        RenderSystem.clear(preserveBackdrop ? GL11.GL_DEPTH_BUFFER_BIT : GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT,
                Minecraft.ON_OSX);
        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        geometry.bind();
        try {
            geometry.drawWithShader(view, projection, GameRenderer.getPositionTexColorShader());
            if (entities != null) entities.draw(view, projection, elapsedMillis);
            if (bootCard != null) bootCard.draw(view, projection, openingElapsed());
        } finally {
            VertexBuffer.unbind();
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableCull();
            RenderSystem.disableDepthTest();
            RenderSystem.disableBlend();
        }
    }

    private static Matrix4f viewOf(CameraPath.Pose camera, Matrix4f destination) {
        return destination.rotationZ(rad(camera.roll())).rotateX(rad(camera.pitch()))
                .rotateY(rad(camera.yaw() + 180)).translate((float) -camera.x(), (float) -camera.y(), (float) -camera.z());
    }

    public static void end() {
        ready = false;
        showingTerrain = false;
    }

    private static float rad(double degrees) {
        return (float) Math.toRadians(degrees);
    }
}
