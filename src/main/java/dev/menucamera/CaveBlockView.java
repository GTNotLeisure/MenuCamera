package dev.menucamera;

import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

import java.io.IOException;

public final class CaveBlockView implements BlockAndTintGetter {
    final int width;
    final int height;
    final int depth;
    private final byte[] ids;
    private final byte[] lightLevel;
    private final short[] lightColor;
    private final BlockState[] states;
    private final boolean[] solid;

    CaveBlockView(CompoundTag scene) throws Exception {
        width = scene.getShort("Width") & 65535;
        height = scene.getShort("Height") & 65535;
        depth = scene.getShort("Length") & 65535;
        int volume = Math.multiplyExact(Math.multiplyExact(width, height), depth);
        ids = scene.getByteArray("BlockData");
        int count = scene.getInt("PaletteMax");
        // The imported 51.1 schematic stores each palette index in one byte.
        if (width == 0 || height == 0 || depth == 0 || count <= 0 || count > 128 || ids.length != volume) {
            throw new IOException("Unsupported cave layout");
        }
        states = new BlockState[count];
        solid = new boolean[count];
        lightLevel = new byte[volume];
        lightColor = new short[volume];
        var palette = scene.getCompound("Palette");
        for (String key : palette.getAllKeys()) {
            int id = palette.getInt(key);
            if (id < 0 || id >= count || states[id] != null) throw new IOException("Invalid cave palette");
            states[id] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), key, false).blockState();
        }
        for (byte id : ids) {
            if ((id & 255) >= count || states[id & 255] == null) throw new IOException("Missing cave block state");
        }
        for (int id = 0; id < count; id++) {
            if (states[id] != null) solid[id] = states[id].isSolidRender(this, BlockPos.ZERO);
        }
        bakeBlockLight();
    }

    static CaveBlockView load() throws Exception {
        try (var input = CaveBlockView.class.getResourceAsStream("/assets/menu_camera/scene/normal_cave.schem")) {
            if (input == null) throw new IOException("Missing cave schematic");
            return new CaveBlockView(NbtIo.readCompressed(input));
        }
    }

    private static short emissionColor(BlockState state) {
        // LightColors.of quantizes the source RGB to four bits per channel.
        if (state.is(Blocks.LAVA) || state.is(Blocks.FURNACE)) return 0xf94;
        if (state.is(Blocks.SOUL_WALL_TORCH)) return 0x4bf;
        if (state.is(Blocks.GLOWSTONE)) return 0xfd8;
        return 0xfeb;
    }

    private void bakeBlockLight() {
        // The production scene importer rebuilds light from emitters. Its brightest path carries
        // a single source color, with smooth blending deferred until the mesh samples each corner.
        var queue = new IntArrayFIFOQueue();
        var directions = Direction.values();
        var blockedFaces = new int[states.length];
        var attenuation = new int[states.length];
        for (int id = 0; id < states.length; id++) {
            var state = states[id];
            if (state == null) continue;
            attenuation[id] = Math.max(1, state.getLightBlock(this, BlockPos.ZERO));
            if (state.canOcclude()) {
                var shape = state.getOcclusionShape(this, BlockPos.ZERO);
                for (Direction face : directions) {
                    if (Block.isFaceFull(shape, face)) blockedFaces[id] |= 1 << face.ordinal();
                }
            }
        }
        for (int i = 0; i < ids.length; i++) {
            var state = states[ids[i] & 255];
            int level = state.getLightEmission();
            if (level == 0) continue;
            lightLevel[i] = (byte) level;
            lightColor[i] = emissionColor(state);
            queue.enqueue(i);
        }
        while (!queue.isEmpty()) {
            int i = queue.dequeueInt();
            int x = i % width, z = i / width % depth, y = i / (width * depth);
            for (Direction face : directions) {
                int neighbor = index(x + face.getStepX(), y + face.getStepY(), z + face.getStepZ());
                if (neighbor < 0) continue;
                int id = ids[neighbor] & 255;
                int level = lightLevel[i] - attenuation[id];
                if (level <= lightLevel[neighbor] || (blockedFaces[ids[i] & 255] & (1 << face.ordinal())) != 0
                        || (blockedFaces[id] & (1 << face.getOpposite().ordinal())) != 0) continue;
                lightLevel[neighbor] = (byte) level;
                lightColor[neighbor] = lightColor[i];
                if (level > 1) queue.enqueue(neighbor);
            }
        }
    }

    private int index(int x, int y, int z) {
        if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= depth) return -1;
        return (y * depth + z) * width + x;
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        int index = index(pos.getX(), pos.getY(), pos.getZ());
        return index < 0 ? Blocks.AIR.defaultBlockState() : states[ids[index] & 255];
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return getBlockState(pos).getFluidState();
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public int getMinBuildHeight() {
        return 0;
    }

    @Override
    public float getShade(Direction face, boolean shade) {
        if (!shade) return 1f;
        return switch (face) {
            case DOWN -> .5f;
            case UP -> 1f;
            case NORTH, SOUTH -> .8f;
            case WEST, EAST -> .6f;
        };
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver resolver) {
        // The scene contains grass and lava. Use the plains grass tint for its vegetation.
        return 0x91bd59;
    }

    @Override
    public LevelLightEngine getLightEngine() {
        throw new UnsupportedOperationException("Static cave lighting");
    }

    @Override
    public int getBrightness(LightLayer layer, BlockPos pos) {
        return layer == LightLayer.BLOCK ? 15 : 0;
    }

    @Override
    public int getRawBrightness(BlockPos pos, int darken) {
        return 15;
    }

    void sampleLight(double x, double y, double z, float[] result) {
        // Light values live at voxel centers. Discard opaque samples to avoid dark seams at exposed faces.
        x -= .5;
        y -= .5;
        z -= .5;
        int baseX = (int) Math.floor(x), baseY = (int) Math.floor(y), baseZ = (int) Math.floor(z);
        double fractionX = x - baseX, fractionY = y - baseY, fractionZ = z - baseZ;
        result[0] = result[1] = result[2] = 0;
        float totalWeight = 0;
        for (int dy = 0; dy < 2; dy++) {
            for (int dz = 0; dz < 2; dz++) {
                for (int dx = 0; dx < 2; dx++) {
                    int index = index(baseX + dx, baseY + dy, baseZ + dz);
                    if (index >= 0 && solid[ids[index] & 255]) continue;
                    float weight = (float) ((dx == 0 ? 1 - fractionX : fractionX)
                            * (dy == 0 ? 1 - fractionY : fractionY) * (dz == 0 ? 1 - fractionZ : fractionZ));
                    totalWeight += weight;
                    if (index < 0) continue;
                    float intensity = weight * lightLevel[index] / 15f;
                    int rgb = lightColor[index];
                    result[0] += intensity * (rgb >> 8 & 15);
                    result[1] += intensity * (rgb >> 4 & 15);
                    result[2] += intensity * (rgb & 15);
                }
            }
        }
        for (int channel = 0; channel < 3; channel++) {
            float level = totalWeight > 0 ? result[channel] / (15f * totalWeight) : 0;
            result[channel] = .29f + .71f * level;
        }
    }
}
