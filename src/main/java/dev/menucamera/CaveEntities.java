package dev.menucamera;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;

final class CaveEntities implements AutoCloseable {
    private static final Vector3f ZERO = new Vector3f();
    private static final Vector3f ONE = new Vector3f(1);
    private static final Matrix4f MODEL_TO_WORLD = new Matrix4f().scaling(-1, -1, 1);
    private final List<Bone> bones = new ArrayList<>();
    private final CaveBlockView blocks;
    private final TextureManager textures;
    private final double duration;
    private final float[] light = new float[3];
    private final Vector3f position = new Vector3f();
    private final Vector3f rotation = new Vector3f();
    private final Vector3f scale = new Vector3f();
    private final Vector3f center = new Vector3f();
    private final Matrix4f modelView = new Matrix4f();
    private ResourceLocation texture;

    private CaveEntities(CaveBlockView blocks, TextureManager textures, double duration) {
        this.blocks = blocks;
        this.textures = textures;
        this.duration = duration;
    }

    static CaveEntities load(Minecraft minecraft, CaveBlockView blocks) throws IOException {
        var geometry = readJson("scene/cave_entities.geo.json")
                .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        var animation = readJson("scene/cave_entities.animation.json")
                .getAsJsonObject("animations").getAsJsonObject("opening");
        var entities = new CaveEntities(blocks, minecraft.getTextureManager(), animation.get("animation_length").getAsDouble());
        try {
            var description = geometry.getAsJsonObject("description");
            float textureWidth = description.get("texture_width").getAsFloat();
            float textureHeight = description.get("texture_height").getAsFloat();
            var named = new LinkedHashMap<String, Bone>();
            var tracks = animation.getAsJsonObject("bones");
            for (var entry : geometry.getAsJsonArray("bones")) {
                var source = entry.getAsJsonObject();
                String name = source.get("name").getAsString();
                var bone = new Bone(source, tracks.has(name) ? tracks.getAsJsonObject(name) : new JsonObject());
                String parentName = source.has("parent") ? source.get("parent").getAsString() : null;
                if (parentName != null) {
                    bone.parent = named.get(parentName);
                    if (bone.parent == null) throw new IOException("Missing parent for cave bone " + name);
                }
                named.put(name, bone);
                entities.bones.add(bone);
                // Static limbs share their nearest animated ancestor's buffer. Keep each
                // animal separate at its root so it samples its own part of the cave.
                if (bone.parent != null && !"entities".equals(parentName) && !tracks.has(name)) {
                    bone.group = bone.parent.group;
                    bone.groupSpace.last().pose().set(bone.parent.groupSpace.last().pose());
                    bone.groupSpace.last().normal().set(bone.parent.groupSpace.last().normal());
                    bone.groupSpace.translate((bone.pivot.x - bone.parent.pivot.x) / 16,
                            (bone.parent.pivot.y - bone.pivot.y) / 16, (bone.pivot.z - bone.parent.pivot.z) / 16);
                    bone.groupSpace.mulPose(new Quaternionf().rotationZYX(
                            bone.restRotation.z, bone.restRotation.y, bone.restRotation.x));
                }
                bone.bake(source, textureWidth, textureHeight);
            }
            for (var bone : entities.bones) bone.upload();
            // Merged geometry follows its draw group's transform. Only meshes and their ancestors animate.
            var required = new HashSet<Bone>();
            for (var bone : entities.bones) {
                if (bone.mesh == null) continue;
                Bone ancestor = bone;
                while (ancestor != null && required.add(ancestor)) ancestor = ancestor.parent;
            }
            entities.bones.removeIf(bone -> !required.contains(bone));
            try (var input = CaveEntities.class.getResourceAsStream("/assets/menu_camera/textures/scene/entities.png")) {
                if (input == null) throw new IOException("Missing cave entity texture");
                var image = new DynamicTexture(NativeImage.read(input));
                try {
                    image.setFilter(false, false);
                    entities.texture = entities.textures.register("menu_camera_cave_entities", image);
                } catch (RuntimeException failure) {
                    image.close();
                    throw failure;
                }
            }
            return entities;
        } catch (Exception failure) {
            entities.close();
            throw failure;
        }
    }

    private static JsonObject readJson(String path) throws IOException {
        try (var input = CaveEntities.class.getResourceAsStream("/assets/menu_camera/" + path)) {
            if (input == null) throw new IOException("Missing cave entity resource " + path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static Vector3f vector(JsonElement value, Vector3f fallback) {
        if (value == null) return new Vector3f(fallback);
        if (value.isJsonPrimitive()) return new Vector3f(value.getAsFloat());
        var array = value.getAsJsonArray();
        return new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat());
    }

    private static float radians(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    void draw(Matrix4f view, Matrix4f projection, long elapsedMillis) {
        double seconds = Math.max(0, elapsedMillis) / 1000.0 % duration;
        RenderSystem.setShaderTexture(0, texture);
        for (var bone : bones) {
            bone.position.sample(seconds, ZERO, position);
            bone.rotation.sample(seconds, ZERO, rotation);
            bone.scale.sample(seconds, ONE, scale);
            // RigBuilder converts Bedrock Y to model-space Y. The production writer
            // then reverses model X and Y when submitting scene vertices.
            Vector3f parentPivot = bone.parent == null ? ZERO : bone.parent.pivot;
            bone.transform.set(bone.parent == null ? MODEL_TO_WORLD : bone.parent.transform)
                    .translate((bone.pivot.x - parentPivot.x + position.x) / 16,
                            (-bone.pivot.y + parentPivot.y - position.y) / 16,
                            (bone.pivot.z - parentPivot.z + position.z) / 16)
                    .rotateZ(bone.restRotation.z + radians(rotation.z))
                    .rotateY(bone.restRotation.y + radians(rotation.y))
                    .rotateX(bone.restRotation.x + radians(rotation.x))
                    .scale(scale);
            if (bone.mesh == null) continue;
            bone.transform.transformPosition(bone.center, center);
            blocks.sampleLight(center.x, center.y, center.z, light);
            RenderSystem.setShaderColor(light[0], light[1], light[2], 1);
            modelView.set(view).mul(bone.transform);
            bone.mesh.bind();
            bone.mesh.drawWithShader(modelView, projection, GameRenderer.getPositionTexColorShader());
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        VertexBuffer.unbind();
    }

    @Override
    public void close() {
        for (var bone : bones) if (bone.mesh != null) bone.mesh.close();
        if (texture != null) {
            textures.release(texture);
            texture = null;
        }
    }

    private static final class Bone {
        final Vector3f pivot;
        final Vector3f restRotation;
        final Vector3f center = new Vector3f();
        final Channel position;
        final Channel rotation;
        final Channel scale;
        final Matrix4f transform = new Matrix4f();
        final PoseStack groupSpace = new PoseStack();
        Bone group = this;
        Bone parent;
        BufferBuilder builder;
        int cubeCount;
        VertexBuffer mesh;

        Bone(JsonObject source, JsonObject animation) {
            pivot = vector(source.get("pivot"), ZERO);
            restRotation = vector(source.get("rotation"), ZERO);
            restRotation.set(radians(restRotation.x), radians(restRotation.y), radians(restRotation.z));
            position = new Channel(animation.get("position"));
            rotation = new Channel(animation.get("rotation"));
            scale = new Channel(animation.get("scale"));
        }

        void bake(JsonObject source, float textureWidth, float textureHeight) {
            if (!source.has("cubes") || source.getAsJsonArray("cubes").isEmpty()) return;
            if (group.builder == null) {
                group.builder = new BufferBuilder(4096);
                group.builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            }
            var consumer = new MeshConsumer(group.builder);
            for (var element : source.getAsJsonArray("cubes")) {
                var cube = element.getAsJsonObject();
                var origin = vector(cube.get("origin"), ZERO);
                var size = vector(cube.get("size"), ZERO);
                var cubePivot = vector(cube.get("pivot"), pivot);
                var cubeRotation = vector(cube.get("rotation"), ZERO);
                var uv = cube.getAsJsonArray("uv");
                float inflate = cube.has("inflate") ? cube.get("inflate").getAsFloat() : 0;
                boolean mirror = cube.has("mirror") && cube.get("mirror").getAsBoolean();
                var shape = new ModelPart.Cube(uv.get(0).getAsInt(), uv.get(1).getAsInt(),
                        origin.x - cubePivot.x, -origin.y - size.y + cubePivot.y, origin.z - cubePivot.z,
                        size.x, size.y, size.z, inflate, inflate, inflate, mirror,
                        textureWidth, textureHeight, EnumSet.allOf(Direction.class));
                groupSpace.pushPose();
                groupSpace.translate((cubePivot.x - pivot.x) / 16, (-cubePivot.y + pivot.y) / 16,
                        (cubePivot.z - pivot.z) / 16);
                groupSpace.mulPose(new Quaternionf().rotationZYX(radians(cubeRotation.z),
                        radians(cubeRotation.y), radians(cubeRotation.x)));
                shape.compile(groupSpace.last(), consumer, 0, 0, 1, 1, 1, 1);
                group.center.add(groupSpace.last().pose().transformPosition(new Vector3f(
                        (origin.x + size.x / 2 - cubePivot.x) / 16, (-origin.y - size.y / 2 + cubePivot.y) / 16,
                        (origin.z + size.z / 2 - cubePivot.z) / 16)));
                groupSpace.popPose();
                group.cubeCount++;
            }
        }

        void upload() {
            if (builder == null) return;
            center.div(cubeCount);
            mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
            mesh.bind();
            try {
                mesh.upload(builder.end());
            } finally {
                VertexBuffer.unbind();
            }
            builder = null;
        }
    }

    /**
     * The source uses constant values, linear keys and uniform Catmull-Rom keys.
     */
    static final class Channel {
        private final Key[] keys;

        Channel(JsonElement source) {
            if (source == null) {
                keys = new Key[0];
            } else if (!source.isJsonObject()) {
                keys = new Key[]{new Key(0, vector(source, ZERO), false)};
            } else {
                keys = source.getAsJsonObject().entrySet().stream().map(entry -> {
                    var value = entry.getValue();
                    boolean cubic = false;
                    if (value.isJsonObject()) {
                        var object = value.getAsJsonObject();
                        cubic = object.has("lerp_mode") && object.get("lerp_mode").getAsString().equals("catmullrom");
                        value = object.has("post") ? object.get("post") : object.get("pre");
                    }
                    return new Key(Double.parseDouble(entry.getKey()), vector(value, ZERO), cubic);
                }).sorted(Comparator.comparingDouble(Key::time)).toArray(Key[]::new);
            }
        }

        private static float cubic(float previous, float from, float to, float next, float t) {
            if (from == to) return to;
            float t2 = t * t, t3 = t2 * t;
            return (2 * t3 - 3 * t2 + 1) * from + (t3 - 2 * t2 + t) * (to - previous) * .5f
                    + (3 * t2 - 2 * t3) * to + (t3 - t2) * (next - from) * .5f;
        }

        void sample(double seconds, Vector3f fallback, Vector3f result) {
            if (keys.length == 0) {
                result.set(fallback);
                return;
            }
            if (seconds < keys[0].time) {
                fallback.lerp(keys[0].value, (float) (seconds / keys[0].time), result);
                return;
            }
            int next = 1;
            while (next < keys.length && seconds >= keys[next].time) next++;
            if (next == keys.length) {
                result.set(keys[next - 1].value);
                return;
            }
            var before = keys[next - 1];
            var after = keys[next];
            float fraction = (float) ((seconds - before.time) / (after.time - before.time));
            if (!after.cubic) {
                before.value.lerp(after.value, fraction, result);
                return;
            }
            var start = keys[Math.max(0, next - 2)].value;
            var end = keys[Math.min(keys.length - 1, next + 1)].value;
            result.set(cubic(start.x, before.value.x, after.value.x, end.x, fraction),
                    cubic(start.y, before.value.y, after.value.y, end.y, fraction),
                    cubic(start.z, before.value.z, after.value.z, end.z, fraction));
        }
    }

    private record Key(double time, Vector3f value, boolean cubic) {
    }

    /**
     * Retains vanilla's box UVs while baking directional shade into the static mesh.
     */
    private static final class MeshConsumer implements VertexConsumer {
        private final BufferBuilder builder;
        private double x, y, z;
        private float u, v, shade;

        MeshConsumer(BufferBuilder builder) {
            this.builder = builder;
        }

        public VertexConsumer vertex(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }

        public VertexConsumer color(int red, int green, int blue, int alpha) {
            return this;
        }

        public VertexConsumer uv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        public VertexConsumer normal(float x, float y, float z) {
            shade = .6f * x * x + .8f * z * z + (y < 0 ? 1 : .5f) * y * y;
            return this;
        }

        public void endVertex() {
            builder.vertex(x, y, z).uv(u, v).color(shade, shade, shade, 1).endVertex();
        }

        public void defaultColor(int red, int green, int blue, int alpha) {
        }

        public void unsetDefaultColor() {
        }
    }
}
