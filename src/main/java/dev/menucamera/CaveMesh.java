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
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.VAOManager;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.DefaultVertexFormat;
import com.gtnewhorizons.angelica.utils.AnimationsRenderUtils;

import dev.menucamera.common.integration.Mods;

public class CaveMesh {

    private final Batch[] batches;

    private CaveMesh(Batch[] batches) {
        this.batches = batches;
    }

    static CaveMesh load(SceneSchematic scene) throws IOException {
        if (scene != null && !scene.usesCave()) {
            return new CaveMesh(new Batch[] { Batch.blocks(scene) });
        }
        try (DataInputStream input = CaveScene.open("terrain")) {
            if (input.readInt() != 2) throw new IOException("Unsupported cave mesh version");
            int count = input.readInt();
            Batch[] batches = new Batch[scene == null ? count : count + 1];
            CaveMesh mesh = new CaveMesh(batches);
            try {
                for (int i = 0; i < count; i++) batches[i] = Batch.terrain(input, scene);
                if (scene != null) batches[count] = Batch.blocks(scene);
                return mesh;
            } catch (IOException | RuntimeException | LinkageError failure) {
                mesh.close();
                throw failure;
            }
        }
    }

    void draw(TextureManager textures) {
        for (Batch batch : batches) {
            textures.bindTexture(batch.texture);
            if (batch.markSprites != null) batch.markSprites.run();
            batch.geometry.render();
        }
    }

    void close() {
        for (Batch batch : batches) if (batch != null) batch.geometry.delete();
    }

    private record Batch(ResourceLocation texture, IVertexArrayObject geometry, Runnable markSprites) {

        private static Batch blocks(SceneSchematic scene) throws IOException {
            if (Mods.Angelica.isModLoaded()) {
                try {
                    return AnimatedBlocks.capture(scene);
                } catch (NoClassDefFoundError | NoSuchMethodError ignored) {
                    // Older Angelica versions do not provide sprite capture.
                }
            }
            return new Batch(TextureMap.locationBlocksTexture, scene.bake(), null);
        }

        private static Batch terrain(DataInputStream input, SceneSchematic scene) throws IOException {
            String name = input.readUTF();
            ResourceLocation texture = CaveScene.texture(name);
            int vertexCount = input.readInt();
            byte[] packed = new byte[vertexCount * 24];
            input.readFully(packed);
            ByteBuffer buffer = BufferUtils.createByteBuffer(packed.length);
            buffer.put(packed);
            buffer.flip();
            if (scene != null) scene.lightTerrain(buffer);

            IIcon sprite = switch (name) {
                case "lava_still" -> Blocks.lava.getIcon(1, 0);
                case "lava_flow" -> Blocks.lava.getIcon(2, 0);
                default -> null;
            };
            Runnable markSprites = null;
            if (sprite != null) {
                texture = TextureMap.locationBlocksTexture;
                mapToAtlas(buffer, sprite);
                if (Mods.Angelica.isModLoaded()) markSprites = AnimatedBlocks.track(sprite);
            } else {
                TextureManager textures = Minecraft.getMinecraft()
                    .getTextureManager();
                if (!(textures.getTexture(texture) instanceof BlockTexture)
                    && !textures.loadTexture(texture, new BlockTexture(texture))) {
                    throw new IOException("Missing cave texture " + texture);
                }
            }
            var geometry = VAOManager
                .allocateMutableVAO(DefaultVertexFormat.POSITION_TEXTURE_COLOR, GL11.GL_TRIANGLES, buffer, vertexCount);
            return new Batch(texture, geometry, markSprites);
        }

        // The mesh stores sprite-local UVs. Rebuild them once per atlas stitch, preserving flow direction.
        private static void mapToAtlas(ByteBuffer vertices, IIcon sprite) {
            int stride = DefaultVertexFormat.POSITION_TEXTURE_COLOR.getVertexSize();
            for (int uv = 3 * Float.BYTES; uv < vertices.limit(); uv += stride) {
                vertices.putFloat(uv, sprite.getInterpolatedU(vertices.getFloat(uv) * 16));
                vertices.putFloat(uv + Float.BYTES, sprite.getInterpolatedV(vertices.getFloat(uv + Float.BYTES) * 16));
            }
        }
    }

    // Keep the optional API out of the default scene's class loading path.
    private static class AnimatedBlocks {

        private static Runnable track(IIcon sprite) {
            try {
                AnimationsRenderUtils.markBlockTextureForUpdate(sprite);
                return () -> AnimationsRenderUtils.markBlockTextureForUpdate(sprite);
            } catch (NoClassDefFoundError | NoSuchMethodError ignored) {
                return null;
            }
        }

        private static Batch capture(SceneSchematic scene) throws IOException {
            try (var sprites = AnimationsRenderUtils.captureSprites()) {
                return new Batch(TextureMap.locationBlocksTexture, scene.bake(), sprites::markUsed);
            }
        }
    }

    /** Match the reference block atlas minification while keeping all 16x16 tiles independent. */
    private static class BlockTexture extends AbstractTexture {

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
