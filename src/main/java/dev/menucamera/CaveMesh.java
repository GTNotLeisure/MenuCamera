package dev.menucamera;

import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.VAOManager;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.DefaultVertexFormat;

final class CaveMesh {

    private final Batch[] batches;

    private CaveMesh(Batch[] batches) {
        this.batches = batches;
    }

    static CaveMesh load() throws IOException {
        try (DataInputStream input = CaveScene.open("terrain")) {
            if (input.readInt() != 2) throw new IOException("Unsupported cave mesh version");
            Batch[] batches = new Batch[input.readInt()];
            CaveMesh mesh = new CaveMesh(batches);
            try {
                for (int i = 0; i < batches.length; i++) batches[i] = new Batch(input);
                return mesh;
            } catch (IOException | RuntimeException failure) {
                mesh.close();
                throw failure;
            }
        }
    }

    void draw(TextureManager textures) {
        for (Batch batch : batches) {
            textures.bindTexture(batch.texture);
            batch.geometry.render();
        }
    }

    void close() {
        for (Batch batch : batches) if (batch != null) batch.geometry.delete();
    }

    private static final class Batch {

        final ResourceLocation texture;
        final IVertexArrayObject geometry;

        Batch(DataInputStream input) throws IOException {
            texture = CaveScene.texture(input.readUTF());
            int vertexCount = input.readInt();
            byte[] packed = new byte[vertexCount * 24];
            input.readFully(packed);
            TextureManager textures = Minecraft.getMinecraft()
                .getTextureManager();
            if (!textures.loadTexture(texture, new BlockTexture(texture))) {
                throw new IOException("Missing cave texture " + texture);
            }
            ByteBuffer buffer = BufferUtils.createByteBuffer(packed.length);
            buffer.put(packed);
            buffer.flip();
            geometry = VAOManager
                .allocateMutableVAO(DefaultVertexFormat.POSITION_TEXTURE_COLOR, GL11.GL_TRIANGLES, buffer, vertexCount);
        }
    }

    /** Match the reference block atlas minification while keeping all 16x16 tiles independent. */
    private static final class BlockTexture extends AbstractTexture {

        private final ResourceLocation resource;

        BlockTexture(ResourceLocation resource) {
            this.resource = resource;
        }

        @Override
        public void loadTexture(IResourceManager resources) throws IOException {
            BufferedImage image;
            try (InputStream input = resources.getResource(resource)
                .getInputStream()) {
                image = ImageIO.read(input);
            }
            if (image == null) throw new IOException("Invalid cave texture " + resource);
            int w = image.getWidth(), h = image.getHeight();
            int levels = Math.max(0, Math.min(Minecraft.getMinecraft().gameSettings.mipmapLevels, 4));
            levels = Math.min(levels, Math.min(Integer.numberOfTrailingZeros(w), Integer.numberOfTrailingZeros(h)));
            int[][] pixels = new int[levels + 1][];
            pixels[0] = image.getRGB(0, 0, w, h, null, 0, w);
            pixels = TextureUtil.generateMipmapData(levels, w, pixels);
            TextureUtil.allocateTextureImpl(getGlTextureId(), levels, w, h, 1);
            TextureUtil.uploadTextureMipmap(pixels, w, h, 0, 0, false, false);
        }
    }
}
