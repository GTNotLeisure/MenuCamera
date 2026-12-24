package dev.menucamera;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.util.ResourceLocation;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;

import dev.menucamera.config.MenuConfig;

public class CaveScene {

    private static CaveMesh terrain;
    private static CaveEntities actors;
    private static boolean failed;
    private static String loadedPath;
    private static boolean activeMachines;
    private static boolean showActors;

    private CaveScene() {}

    public static boolean isReady() {
        return terrain != null && actors != null;
    }

    static ResourceLocation texture(String name) {
        return new ResourceLocation("menu_camera", "textures/scene/" + name + ".png");
    }

    static DataInputStream open(String name) throws IOException {
        String path = "/assets/menu_camera/scene/" + name + ".mesh.gz";
        InputStream data = CaveScene.class.getResourceAsStream(path);
        if (data == null) throw new FileNotFoundException(path);
        return new DataInputStream(new BufferedInputStream(new GZIPInputStream(data)));
    }

    public static boolean prepare() {
        if (failed) return false;
        if (MenuConfig.scenePath.equals(loadedPath) && activeMachines == MenuConfig.activeMachines) return isReady();
        try {
            if (actors == null) {
                actors = new CaveEntities();
                if (Minecraft.getMinecraft()
                    .getResourceManager() instanceof IReloadableResourceManager resources) {
                    resources.registerReloadListener(manager -> loadedPath = null);
                }
            }
            loadedPath = MenuConfig.scenePath;
            activeMachines = MenuConfig.activeMachines;
            var next = loadScene(loadedPath.trim());
            if (terrain != null) terrain.close();
            terrain = next;
        } catch (IOException | RuntimeException e) {
            failed = true;
            LogManager.getLogger("Menu Camera")
                .error("Could not load cave geometry", e);
        }
        return isReady();
    }

    private static CaveMesh loadScene(String path) throws IOException {
        if (!path.isEmpty() && !path.equals("normal_cave.schem")) {
            try {
                var scene = SceneSchematic.load(path, activeMachines);
                var mesh = CaveMesh.load(scene);
                showActors = scene.usesCave();
                return mesh;
            } catch (IOException | RuntimeException | LinkageError failure) {
                LogManager.getLogger("Menu Camera")
                    .warn("Using the original cave after failing to load " + path, failure);
            }
        }
        showActors = true;
        return CaveMesh.load(null);
    }

    /**
     * Renders the static menu cave from a world-space camera.
     *
     * @return true after the frame was submitted, false before the resources are available
     */
    public static boolean draw(float x, float y, float z, float yaw, float pitch, float fov, int width, int height,
        long elapsedMs) {
        return draw(new CameraPath.Pose(x, y, z, yaw, pitch, 0), fov, width, height, elapsedMs, false, null);
    }

    static boolean draw(CameraPath.Pose camera, float fov, int width, int height, long elapsed,
        boolean preserveBackdrop, Runnable worldOverlay) {
        if (width <= 0 || height <= 0 || !prepare()) return false;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        double top = .05 * Math.tan(Math.toRadians(fov) * .5);
        double right = top * width / height;
        GL11.glFrustum(-right, right, -top, top, .05, 256);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        try {
            GL11.glLoadIdentity();
            GL11.glRotated(camera.roll(), 0, 0, 1);
            GL11.glRotated(camera.pitch(), 1, 0, 0);
            GL11.glRotated(camera.yaw() + 180, 0, 1, 0);
            GL11.glTranslated(-camera.x(), -camera.y(), -camera.z());
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glCullFace(GL11.GL_BACK);
            GL11.glFrontFace(GL11.GL_CCW);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GEQUAL, .1f);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glClearColor(.055f, .065f, .085f, 1);
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT | (preserveBackdrop ? 0 : GL11.GL_COLOR_BUFFER_BIT));
            TextureManager textures = Minecraft.getMinecraft()
                .getTextureManager();
            terrain.draw(textures);
            if (showActors) actors.draw(textures, elapsed);
            if (worldOverlay != null) worldOverlay.run();
            return true;
        } finally {
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_TEXTURE);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }
}
