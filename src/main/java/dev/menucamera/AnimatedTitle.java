package dev.menucamera;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

public final class AnimatedTitle {

    private static final ResourceLocation[] SHEETS = new ResourceLocation[9];
    private static final ResourceLocation EDITION = new ResourceLocation("menu_camera", "textures/title/edition.png");
    private static final float WIDTH = 256 * 1.8f, HEIGHT = WIDTH * 749 / 2403;
    static {
        for (int i = 0; i < SHEETS.length; i++) {
            SHEETS[i] = new ResourceLocation("menu_camera", "textures/title/frames_" + i + ".png");
        }
    }

    private AnimatedTitle() {}

    static void prepare() {
        for (ResourceLocation sheet : SHEETS) Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(sheet);
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(EDITION);
    }

    public static void draw(int screenWidth, long elapsedMillis) {
        int frame = elapsedMillis < 0 ? 68 : (int) Math.min(68, Math.max(0, (elapsedMillis - 1000) / 40));
        int row = frame % 8;
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        texturedRect(
            SHEETS[frame / 8],
            (screenWidth - WIDTH) / 2,
            74 - HEIGHT,
            WIDTH,
            HEIGHT,
            (row % 2) * .5f,
            (row / 2) * .25f,
            .5f,
            .25f);
        float scale = decorationScale(elapsedMillis, 2700);
        if (scale > 0) texturedRect(
            EDITION,
            screenWidth / 2f - 64 * scale,
            74 - 7 * scale,
            128 * scale,
            14 * scale,
            0,
            0,
            1,
            14 / 16f);
    }

    public static float decorationScale(long elapsed, long delay) {
        if (elapsed < 0) return 1;
        return (float) CameraPath.bezier(Math.max(0, Math.min(1, (elapsed - delay) / 500.0)), .34, 1.36, .51, 1.16);
    }

    static void texturedRect(ResourceLocation texture, float x, float y, float width, float height, float u, float v,
        float du, float dv) {
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        Tessellator mesh = Tessellator.instance;
        mesh.startDrawingQuads();
        mesh.addVertexWithUV(x, y + height, 0, u, v + dv);
        mesh.addVertexWithUV(x + width, y + height, 0, u + du, v + dv);
        mesh.addVertexWithUV(x + width, y, 0, u + du, v);
        mesh.addVertexWithUV(x, y, 0, u, v);
        mesh.draw();
    }
}
