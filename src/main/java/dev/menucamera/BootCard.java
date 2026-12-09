package dev.menucamera;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

final class BootCard implements AutoCloseable {
    private final VertexBuffer plane = new VertexBuffer(VertexBuffer.Usage.STATIC);
    private final int texture = TextureUtil.generateTextureId();

    BootCard(int width, int height, Matrix4f initialView) {
        TextureUtil.prepareImage(texture, width, height);
        GlStateManager._bindTexture(texture);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager._glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        float distance = 10f;
        float top = distance / (2f * 1.07f);
        float right = top * width / height;
        // Extend the solid red margins behind the cave opening, as in the reference.
        right *= 16;
        top *= 16;
        Matrix4f toWorld = new Matrix4f(initialView).invert();
        var quad = Tesselator.getInstance().getBuilder();
        quad.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        quad.vertex(toWorld, -right, -top, -distance).uv(-7.5f, -7.5f).endVertex();
        quad.vertex(toWorld, right, -top, -distance).uv(8.5f, -7.5f).endVertex();
        quad.vertex(toWorld, right, top, -distance).uv(8.5f, 8.5f).endVertex();
        quad.vertex(toWorld, -right, top, -distance).uv(-7.5f, 8.5f).endVertex();
        plane.bind();
        try {
            plane.upload(quad.end());
        } finally {
            VertexBuffer.unbind();
        }
    }

    void draw(Matrix4f view, Matrix4f projection, long elapsedMillis) {
        // renderUIInWorld stops once the reference's exponential transition reaches one.
        if (Math.exp(elapsedMillis / 1000.0 - 4) * 10 - .2 >= 1) return;
        RenderSystem.setShaderTexture(0, texture);
        plane.bind();
        plane.drawWithShader(view, projection, GameRenderer.getPositionTexShader());
    }

    public void close() {
        plane.close();
        TextureUtil.releaseTextureId(texture);
    }
}
