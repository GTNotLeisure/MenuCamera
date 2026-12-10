package dev.menucamera;

import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

public class BootCard {

    private static int texture;
    private static float aspect;
    private static boolean consumed;

    private BootCard() {}

    public static void captureFront() {
        capture(GL11.GL_FRONT);
    }

    public static void captureBack() {
        capture(GL11.GL_BACK);
    }

    private static void capture(int buffer) {
        if (consumed || texture != 0 || !Display.isCreated()) return;
        int width = Display.getWidth(), height = Display.getHeight();
        if (width <= 0 || height <= 0) return;
        int boundTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean separate = GLContext.getCapabilities().OpenGL30
            || GLContext.getCapabilities().GL_ARB_framebuffer_object;
        boolean ext = !separate && GLContext.getCapabilities().GL_EXT_framebuffer_object;
        int framebuffer = 0;
        if (separate) {
            framebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);
        } else if (ext) {
            framebuffer = GL11.glGetInteger(EXTFramebufferObject.GL_FRAMEBUFFER_BINDING_EXT);
            EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, 0);
        }
        int readBuffer = GL11.glGetInteger(GL11.GL_READ_BUFFER);
        try {
            GL11.glReadBuffer(buffer);
            texture = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB, 0, 0, width, height, 0);
            aspect = (float) width / height;
        } finally {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, boundTexture);
            GL11.glReadBuffer(readBuffer);
            if (separate) GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer);
            else if (ext)
                EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, framebuffer);
        }
    }

    static void draw(long elapsed, float fieldOfView) {
        if (texture == 0 || elapsed < 0 || Math.exp(elapsed / 1000.0 - 4) * 10 - .2 >= 1) return;
        CameraPath.Pose start = CameraPath.ENTRANCE;
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(start.x(), start.y(), start.z());
            GL11.glRotated(-start.yaw() - 180, 0, 1, 0);
            GL11.glRotated(-start.pitch(), 1, 0, 0);
            GL11.glRotated(-start.roll(), 0, 0, 1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL11.glColor4f(1, 1, 1, 1);
            float distance = 10;
            float top = distance * (float) Math.tan(Math.toRadians(fieldOfView) * .5);
            float right = top * aspect;
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(0, 0);
            GL11.glVertex3f(-right, -top, -distance);
            GL11.glTexCoord2f(1, 0);
            GL11.glVertex3f(right, -top, -distance);
            GL11.glTexCoord2f(1, 1);
            GL11.glVertex3f(right, top, -distance);
            GL11.glTexCoord2f(0, 1);
            GL11.glVertex3f(-right, top, -distance);
            GL11.glEnd();
        } finally {
            GL11.glPopMatrix();
        }
    }

    static void finish() {
        consumed = true;
        if (texture != 0) GL11.glDeleteTextures(texture);
        texture = 0;
    }
}
