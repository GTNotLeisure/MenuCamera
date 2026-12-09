package dev.menucamera;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;

final class CaveMesh {
    static VertexBuffer load(Minecraft mc, CaveBlockView blocks) {
        var mesh = new BufferBuilder(1024 * 1024);
        mesh.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        var vertices = new CaveVertexConsumer(mesh, blocks);
        var renderer = mc.getBlockRenderer();
        var pose = new PoseStack();
        var random = RandomSource.create();
        for (int y = 0; y < blocks.height; y++) {
            for (int z = 0; z < blocks.depth; z++) {
                for (int x = 0; x < blocks.width; x++) {
                    var pos = new BlockPos(x, y, z);
                    var state = blocks.getBlockState(pos);
                    if (state.isAir() || state.is(Blocks.BARRIER)) continue;
                    if (state.getRenderShape() == RenderShape.MODEL) {
                        vertices.block(state.getLightEmission());
                        pose.pushPose();
                        pose.translate(x, y, z);
                        // Vanilla supplies shape-aware culling, biome tint, model offsets and corner AO.
                        renderer.getModelRenderer().tesselateBlock(blocks, renderer.getBlockModel(state), state,
                                pos, pose, vertices, true, random, state.getSeed(pos), OverlayTexture.NO_OVERLAY);
                        pose.popPose();
                    }
                    var fluid = state.getFluidState();
                    if (!fluid.isEmpty()) {
                        // LiquidBlockRenderer emits section-local coordinates, including across section seams.
                        vertices.fluid(x & ~15, y & ~15, z & ~15);
                        renderer.renderLiquid(pos, blocks, vertices, state, fluid);
                    }
                }
            }
        }
        var gpu = new VertexBuffer(VertexBuffer.Usage.STATIC);
        gpu.bind();
        try {
            gpu.upload(mesh.end());
        } catch (Exception failure) {
            gpu.close();
            throw failure;
        } finally {
            VertexBuffer.unbind();
        }
        return gpu;
    }
}
