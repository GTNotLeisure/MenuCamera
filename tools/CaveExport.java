package dev.menucamera;

import com.google.gson.JsonArray;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Build-time bridge to the 1.20.1 vanilla block models and the reference cave renderer. */
final class CaveExport {
    private static final Path OUTPUT = Path.of("export");

    static byte[] vertices(BufferBuilder.RenderedBuffer mesh) {
        var data = mesh.vertexBuffer().duplicate();
        byte[] bytes = new byte[data.remaining()];
        data.get(bytes);
        return bytes;
    }

    static DataOutputStream output(String name) throws IOException {
        Files.createDirectories(OUTPUT);
        return new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(OUTPUT.resolve(name))));
    }

    static void terrain(Minecraft mc, BufferBuilder.RenderedBuffer mesh) {
        try (var file = output("terrain.raw")) {
            file.write(vertices(mesh));
            var sprites = new JsonArray();
            var atlas = mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
            var manager = mc.getResourceManager();
            var textures = manager.listResources("textures/block", path -> path.getPath().endsWith(".png"));
            for (var entry : textures.entrySet()) {
                var resource = entry.getKey();
                String path = resource.getPath();
                var id = new ResourceLocation(resource.getNamespace(), path.substring(9, path.length() - 4));
                var sprite = atlas.apply(id);
                if (!sprite.contents().name().equals(id)) continue;
                var values = new JsonArray();
                values.add(id.getPath());
                values.add(sprite.getU0());
                values.add(sprite.getV0());
                values.add(sprite.getU1());
                values.add(sprite.getV1());
                sprites.add(values);
                Path destination = OUTPUT.resolve(path);
                Files.createDirectories(destination.getParent());
                try (var stream = entry.getValue().open()) {
                    Files.copy(stream, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                var metadata = manager.getResource(new ResourceLocation(resource.getNamespace(), path + ".mcmeta"));
                if (metadata.isPresent()) {
                    try (var stream = metadata.get().open()) {
                        Files.copy(stream, Path.of(destination + ".mcmeta"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            Files.writeString(OUTPUT.resolve("sprites.json"), sprites.toString());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
