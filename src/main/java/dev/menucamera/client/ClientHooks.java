package dev.menucamera.client;

import java.lang.ref.WeakReference;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiCreateFlatWorld;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiFlatPresets;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiRenameWorld;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenAddServer;
import net.minecraft.client.gui.GuiScreenOptionsSounds;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.gui.GuiScreenServerList;
import net.minecraft.client.gui.GuiScreenWorking;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.gui.GuiSnooper;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.gui.stream.GuiStreamOptions;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.util.MathHelper;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.GuiModList;
import cpw.mods.fml.client.config.GuiConfig;
import dev.menucamera.BootCard;
import dev.menucamera.CameraPath.View;
import dev.menucamera.CaveScene;
import dev.menucamera.MenuBackground;
import dev.menucamera.MenuEntrance;
import dev.menucamera.config.MenuConfig;

public class ClientHooks {

    private static final AngelicaVideoScreens VIDEO_SCREENS = new AngelicaVideoScreens();
    private static boolean initialized;
    private static boolean terrainVisible;
    private static View previous = View.TITLE;
    private static WeakReference<GuiScreen> drawnScreen = new WeakReference<>(null);

    private ClientHooks() {}

    public static void register() {
        initialized = true;
    }

    public static void loadingFinished() {
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        if (!initialized || !isTitle(screen)) return;
        BootCard.captureFront();
        if (CaveScene.prepare() && screen instanceof CustomTitle custom) custom.menuCamera$prepareText();
    }

    public static boolean isTitle(GuiScreen screen) {
        return screen instanceof GuiMainMenu || (MenuConfig.overrideCustomMainMenu && screen instanceof CustomTitle
            && ((CustomTitle) screen).menuCamera$isRoot());
    }

    private static View route(GuiScreen screen) {
        if (isTitle(screen)) return View.TITLE;
        if (screen instanceof GuiDownloadTerrain || screen instanceof GuiConnecting
            || screen instanceof GuiScreenWorking) return View.TRAVEL;
        if (screen instanceof GuiSelectWorld || screen instanceof GuiRenameWorld
            || screen instanceof GuiCreateWorld
            || screen instanceof GuiCreateFlatWorld
            || screen instanceof GuiFlatPresets) return View.WORLDS;
        if (screen instanceof GuiModList) return View.MOD_LIST;
        if (screen instanceof VideoOptionsScreen || VIDEO_SCREENS.get(screen.getClass())) return View.VIDEO;
        if (screen instanceof GuiDisconnected) return View.DISCONNECTED;
        if (screen instanceof GuiScreenServerList) return View.DIRECT_CONNECT;
        if (screen instanceof GuiMultiplayer || screen instanceof GuiScreenAddServer) return View.SERVERS;
        if (screen instanceof GuiOptions || screen instanceof GuiVideoSettings
            || screen instanceof GuiControls
            || screen instanceof GuiLanguage
            || screen instanceof GuiScreenResourcePacks
            || screen instanceof GuiSnooper
            || screen instanceof GuiScreenOptionsSounds
            || screen instanceof GuiStreamOptions
            || screen instanceof GuiConfig) return View.OPTIONS;
        if (screen instanceof GuiYesNo) return previous;
        return null;
    }

    public interface ScreenDraw {

        void draw(int mouseX, int mouseY);
    }

    public static void drawScreen(GuiScreen screen, int x, int y, ScreenDraw original) {
        drawScreen(screen, x, y, original, null);
    }

    public static void drawScreen(GuiScreen screen, int x, int y, ScreenDraw original, View builtin) {
        Minecraft mc = Minecraft.getMinecraft();
        boolean receiving = screen instanceof GuiDownloadTerrain;
        if (!initialized || (mc.theWorld != null && !receiving)) {
            original.draw(x, y);
            return;
        }
        terrainVisible = receiving && mc.theWorld != null
            && mc.thePlayer != null
            && mc.renderViewEntity != null
            && mc.theWorld.getChunkFromBlockCoords(
                MathHelper.floor_double(mc.thePlayer.posX),
                MathHelper.floor_double(mc.thePlayer.posZ)).isChunkLoaded;
        View target = builtin == null ? route(screen) : builtin;
        try {
            if (terrainVisible || !MenuBackground.draw(screen, target)) {
                if (drawnScreen.get() != null) drawnScreen.clear();
                original.draw(x, y);
                return;
            }
            if (target != null) previous = target;
            if (drawnScreen.get() != screen) drawnScreen = new WeakReference<>(screen);
            if (target == View.TITLE) {
                drawTitle(screen, x, y, original);
            } else {
                original.draw(x, y);
            }
        } finally {
            terrainVisible = false;
            MenuBackground.end();
        }
    }

    private static void drawTitle(GuiScreen screen, int x, int y, ScreenDraw original) {
        MenuEntrance entrance = MenuBackground.titleEntrance();
        long elapsed = MenuBackground.openingElapsed();
        if (elapsed < 0) {
            TitleFade.release();
            original.draw(x, y);
            return;
        }
        if (entrance.alpha() <= 0) return;
        if (entrance.alpha() < 1) TitleFade.capture();
        int mouseX = -1;
        int mouseY = -1;
        if (MenuEntrance.acceptsInput(elapsed)) {
            float[] mouse = entrance.mouse(x, y, screen.width, screen.height);
            mouseX = (int) mouse[0];
            mouseY = (int) mouse[1];
        }
        GL11.glPushMatrix();
        try {
            entrance.apply(screen.width, screen.height);
            original.draw(mouseX, mouseY);
        } finally {
            GL11.glPopMatrix();
        }
        if (entrance.alpha() < 1) TitleFade.draw(1 - entrance.alpha());
        else TitleFade.release();
    }

    public static boolean hasScene(GuiScreen screen) {
        return screen != null && screen == drawnScreen.get();
    }

    public static boolean hidesBackground() {
        return terrainVisible || MenuBackground.active();
    }

    public static boolean transformingInput(GuiScreen screen) {
        return hasScene(screen) && isTitle(screen) && MenuBackground.openingElapsed() >= 0;
    }

    public static boolean blockInput(GuiScreen screen) {
        return transformingInput(screen) && !MenuEntrance.acceptsInput(MenuBackground.openingElapsed());
    }

    public static boolean canDrawLoading() {
        return initialized && CaveScene.isReady();
    }

    public static boolean drawTravel(int width, int height) {
        if (!canDrawLoading()) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != null) return false;
        try {
            return MenuBackground.drawTravel(width, height);
        } finally {
            MenuBackground.end();
        }
    }
}
