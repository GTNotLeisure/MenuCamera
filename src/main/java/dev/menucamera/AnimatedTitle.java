package dev.menucamera;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;

public final class AnimatedTitle {
    private static final int FRAME_WIDTH = 600;
    private static final int FRAME_HEIGHT = 187;
    private static final int LAST_FRAME = 68;
    // The modern logo's 256-pixel parent sets the animated child's width to 100%.
    private static final float CANVAS_WIDTH = 256 * 1.8f;
    private static final float CANVAS_HEIGHT = CANVAS_WIDTH * 749 / 2403;
    private static final float LOGO_BOTTOM = 74;
    private static final ResourceLocation[] sheets = new ResourceLocation[9];
    private static final ResourceLocation EDITION = new ResourceLocation("textures/gui/title/edition.png");

    static void prepare(Minecraft mc) throws IOException {
        for (int i = 0; i < sheets.length; i++) {
            if (sheets[i] != null) continue;
            try (var in = AnimatedTitle.class.getResourceAsStream("/assets/menu_camera/textures/title/frames_" + i + ".png")) {
                if (in == null) throw new IOException("Missing title sheet " + i);
                var texture = new DynamicTexture(NativeImage.read(in));
                texture.setFilter(true, false);
                sheets[i] = mc.getTextureManager().register("menu_camera_title_" + i, texture);
            }
        }
    }

    public static boolean draw(GuiGraphics graphics, int width, long elapsed, float alpha) {
        if (sheets[8] == null) return false;
        if (alpha <= 0) return true;
        int frame = elapsed < 0 ? LAST_FRAME : (int) Math.min(LAST_FRAME, Math.max(0, (elapsed - 1000) / 40));
        int row = frame % 8;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.setColor(1, 1, 1, alpha);
        graphics.pose().pushPose();
        graphics.pose().translate((width - CANVAS_WIDTH) / 2, LOGO_BOTTOM - CANVAS_HEIGHT, 0);
        graphics.pose().scale(CANVAS_WIDTH / FRAME_WIDTH, CANVAS_HEIGHT / FRAME_HEIGHT, 1);
        graphics.blit(sheets[frame / 8], 0, 0, (row % 2) * FRAME_WIDTH, (row / 2) * FRAME_HEIGHT,
                FRAME_WIDTH, FRAME_HEIGHT, FRAME_WIDTH * 2, FRAME_HEIGHT * 4);
        graphics.pose().popPose();
        float scale = decorationScale(elapsed, 2700);
        if (scale > 0) {
            graphics.pose().pushPose();
            graphics.pose().translate(width / 2f, 74, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.blit(EDITION, -64, -7, 0, 0, 128, 14, 128, 16);
            graphics.pose().popPose();
        }
        graphics.setColor(1, 1, 1, 1);
        return true;
    }

    public static float decorationScale(long elapsed, long delay) {
        if (elapsed < 0) return 1;
        return (float) CameraPath.bezier(Math.max(0, Math.min(1, (elapsed - delay) / 500.0)), .34, 1.36, .51, 1.16);
    }
}
