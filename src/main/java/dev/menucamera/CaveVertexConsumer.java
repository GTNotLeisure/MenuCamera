package dev.menucamera;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;

final class CaveVertexConsumer implements VertexConsumer {
    private final BufferBuilder mesh;
    private final CaveBlockView blocks;
    private final float[] light = new float[3];
    private double x, y, z;
    private int offsetX, offsetY, offsetZ;
    private float u, v;
    private int red, green, blue, alpha;
    private float normalX, normalY, normalZ;
    private boolean fluid;
    private float emission;

    CaveVertexConsumer(BufferBuilder mesh, CaveBlockView blocks) {
        this.mesh = mesh;
        this.blocks = blocks;
    }

    void block(int emission) {
        offsetX = offsetY = offsetZ = 0;
        fluid = false;
        this.emission = emission / 15f;
    }

    void fluid(int sectionX, int sectionY, int sectionZ) {
        offsetX = sectionX;
        offsetY = sectionY;
        offsetZ = sectionZ;
        fluid = true;
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
        this.x = x + offsetX;
        this.y = y + offsetY;
        this.z = z + offsetZ;
        return this;
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha) {
        this.red = red;
        this.green = green;
        this.blue = blue;
        this.alpha = alpha;
        return this;
    }

    @Override
    public VertexConsumer uv(float u, float v) {
        this.u = u;
        this.v = v;
        return this;
    }

    @Override
    public VertexConsumer overlayCoords(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer uv2(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
        normalX = x;
        normalY = y;
        normalZ = z;
        return this;
    }

    @Override
    public void endVertex() {
        if (fluid) {
            // Lava remains emissive while vanilla's side shading and atlas animation are retained.
            light[0] = light[1] = light[2] = 1;
        } else {
            blocks.sampleLight(x + normalX * .01, y + normalY * .01, z + normalZ * .01, light);
            for (int channel = 0; channel < 3; channel++) light[channel] = Math.max(emission, light[channel]);
        }
        mesh.vertex(x, y, z).uv(u, v)
                .color(red / 255f * light[0], green / 255f * light[1], blue / 255f * light[2], alpha / 255f)
                .endVertex();
    }

    @Override
    public void defaultColor(int red, int green, int blue, int alpha) {
        color(red, green, blue, alpha);
    }

    @Override
    public void unsetDefaultColor() {
    }
}
