package dev.menucamera.client;

import java.nio.ByteBuffer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

final class TitleFade {

    private static int texture;
    private static int width;
    private static int height;

    private TitleFade() {}

    static void capture() {
        Minecraft mc = Minecraft.getMinecraft();
        GL11.glPushAttrib(GL11.GL_TEXTURE_BIT);
        try {
            if (texture == 0 || width != mc.displayWidth || height != mc.displayHeight) {
                release();
                width = mc.displayWidth;
                height = mc.displayHeight;
                texture = GL11.glGenTextures();
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
                GL11.glTexImage2D(
                    GL11.GL_TEXTURE_2D,
                    0,
                    GL11.GL_RGB8,
                    width,
                    height,
                    0,
                    GL11.GL_RGB,
                    GL11.GL_UNSIGNED_BYTE,
                    (ByteBuffer) null);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            } else {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            }
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
        } finally {
            GL11.glPopAttrib();
        }
    }

    static void draw(float opacity) {
        ScaledResolution scale = new ScaledResolution(Minecraft.getMinecraft(), width, height);
        double right = scale.getScaledWidth_double();
        double bottom = scale.getScaledHeight_double();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1, 1, 1, opacity);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(0, 1);
            GL11.glVertex2d(0, 0);
            GL11.glTexCoord2f(0, 0);
            GL11.glVertex2d(0, bottom);
            GL11.glTexCoord2f(1, 0);
            GL11.glVertex2d(right, bottom);
            GL11.glTexCoord2f(1, 1);
            GL11.glVertex2d(right, 0);
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
        }
    }

    static void release() {
        if (texture != 0) GL11.glDeleteTextures(texture);
        texture = 0;
    }
}
