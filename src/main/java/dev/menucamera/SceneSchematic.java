package dev.menucamera;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.gtnhlib.client.renderer.TessellatorManager;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.VertexBufferType;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.DefaultVertexFormat;

public class SceneSchematic implements IBlockAccess {

    private static final Pattern STATE = Pattern.compile("([^\\[]+)(?:\\[meta=(\\d+)(?:,activeMeta=(\\d+))?\\])?");
    private static final State AIR = new State(Blocks.air, 0);
    private final int width, height, length;
    private final State[] states;
    private final TileEntity[] tiles;
    private final boolean cave;
    private final byte[] lighting;

    private record State(Block block, int meta) {

        private static State parse(String name, boolean active) throws IOException {
            var match = STATE.matcher(name);
            if (!match.matches()) throw new IOException("Unsupported scene state " + name);
            Block block = Block.getBlockFromName(match.group(1));
            if (block == null) throw new IOException("Missing scene block " + name);
            String meta = active && match.group(3) != null ? match.group(3) : match.group(2);
            return block == Blocks.air ? AIR : new State(block, meta == null ? 0 : Integer.parseInt(meta));
        }
    }

    private static InputStream open(String path) throws IOException {
        var client = Minecraft.getMinecraft();
        if (path.equals("gtnh_cave.schem")) {
            return client.getResourceManager()
                .getResource(new ResourceLocation(MenuCamera.MOD_ID, "scene/" + path))
                .getInputStream();
        }
        Path file = client.mcDataDir.toPath()
            .resolve(path);
        if (!Files.isRegularFile(file)) throw new IOException("Missing scene file " + file);
        return Files.newInputStream(file);
    }

    public static SceneSchematic load(String path, boolean active) throws IOException {
        try (var stream = open(path);
            var input = new DataInputStream(new BufferedInputStream(new GZIPInputStream(stream)))) {
            var root = CompressedStreamTools.func_152456_a(input, new NBTSizeTracker(16L << 20));
            return new SceneSchematic(root, active);
        }
    }

    private SceneSchematic(NBTTagCompound root, boolean active) throws IOException {
        width = root.getShort("Width");
        height = root.getShort("Height");
        length = root.getShort("Length");
        int count = root.getInteger("PaletteMax");
        if (root.getInteger("Version") != 2 || width <= 0
            || height <= 0
            || length <= 0
            || (long) width * height * length > 1048576
            || count <= 0
            || count > 65536) {
            throw new IOException("Invalid scene dimensions, palette or version");
        }
        // The original palette is already rendered by the higher detail cave mesh.
        var metadata = root.getCompoundTag("Metadata");
        int baked = metadata.getInteger("MenuCameraBasePalette");
        if (baked < 0 || baked > count) throw new IOException("Invalid baked palette size");
        cave = baked > 0;
        lighting = metadata.getByteArray(active ? "MenuCameraLight" : "MenuCameraIdleLight");
        if (lighting.length != 0 && lighting.length != (width + 1) * (height + 1) * (length + 1) * 6) {
            throw new IOException("Invalid scene lighting dimensions");
        }
        var names = root.getCompoundTag("Palette");
        var palette = new State[count];
        for (String name : names.func_150296_c()) {
            int id = names.getInteger(name);
            if (id < 0 || id >= count || palette[id] != null) throw new IOException("Invalid palette index " + id);
            palette[id] = id < baked ? AIR : State.parse(name, active);
        }
        states = new State[width * height * length];
        tiles = new TileEntity[states.length];
        byte[] data = root.getByteArray("BlockData");
        int cursor = 0;
        for (int i = 0; i < states.length; i++) {
            int id = 0;
            for (int shift = 0;; shift += 7) {
                if (cursor >= data.length || shift > 14) throw new IOException("Invalid block data");
                int part = data[cursor++] & 255;
                id |= (part & 127) << shift;
                if (part < 128) break;
            }
            if (id >= count || palette[id] == null) throw new IOException("Unknown block index " + id);
            states[i] = palette[id];
        }
        if (cursor != data.length) throw new IOException("Excess block data");
        var entities = root.getTagList("BlockEntities", 10);
        for (int i = 0; i < entities.tagCount(); i++) {
            var tag = entities.getCompoundTagAt(i);
            int[] pos = tag.getIntArray("Pos");
            if (pos.length != 3) throw new IOException("Missing block entity position");
            int at = index(pos[0], pos[1], pos[2]);
            if (at < 0) throw new IOException("Block entity outside scene");
            State state = states[at];
            if (state == AIR) continue;
            TileEntity tile = state.block.createTileEntity(null, state.meta);
            if (tile == null) throw new IOException("Missing tile for " + state.block);
            tag.setInteger("x", pos[0]);
            tag.setInteger("y", pos[1]);
            tag.setInteger("z", pos[2]);
            if (!active && tag.hasKey("mActive")) tag.setBoolean("mActive", false);
            tile.readFromNBT(tag);
            tiles[at] = tile;
        }
    }

    public boolean usesCave() {
        return cave;
    }

    public IVertexArrayObject bake() throws IOException {
        var renderer = new RenderBlocks(this);
        var tess = TessellatorManager.startCapturingDirect(DefaultVertexFormat.POSITION_TEXTURE_COLOR);
        try {
            tess.startDrawingQuads();
            for (int i = 0; i < states.length; i++) {
                if (states[i] == AIR) continue;
                renderer.renderBlockByRenderType(states[i].block, i % width, i / (width * length), i / width % length);
            }
            if (tess.isEmpty()) throw new IOException("No visible scene geometry");
            applyLight(tess.getWriteBuffer(), 0, 255);
            return tess.uploadToVBO(VertexBufferType.IMMUTABLE);
        } finally {
            TessellatorManager.stopCapturingDirect();
        }
    }

    void lightTerrain(ByteBuffer vertices) {
        applyLight(vertices, 3, 96);
    }

    // Six bytes per corner: RGB tint for the new blocks and RGB gain for the pre-lit cave.
    private void applyLight(ByteBuffer vertices, int channel, int scale) {
        if (lighting.length == 0) return;
        int stride = DefaultVertexFormat.POSITION_TEXTURE_COLOR.getVertexSize();
        for (int i = 0; i < vertices.limit(); i += stride) {
            int x = Math.round(vertices.getFloat(i));
            int y = Math.round(vertices.getFloat(i + 4));
            int z = Math.round(vertices.getFloat(i + 8));
            if (x < 0 || x > width || y < 0 || y > height || z < 0 || z > length) continue;
            int sample = ((y * (length + 1) + z) * (width + 1) + x) * 6 + channel;
            for (int c = 0; c < 3; c++) {
                int offset = i + stride - 4 + c;
                int value = (vertices.get(offset) & 255) * (lighting[sample + c] & 255);
                vertices.put(offset, (byte) Math.min(255, (value + scale / 2) / scale));
            }
        }
    }

    private int index(int x, int y, int z) {
        if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= length) return -1;
        return (y * length + z) * width + x;
    }

    private State state(int x, int y, int z) {
        int i = index(x, y, z);
        return i < 0 ? AIR : states[i];
    }

    @Override
    public Block getBlock(int x, int y, int z) {
        return state(x, y, z).block;
    }

    @Override
    public int getBlockMetadata(int x, int y, int z) {
        return state(x, y, z).meta;
    }

    @Override
    public TileEntity getTileEntity(int x, int y, int z) {
        int i = index(x, y, z);
        return i < 0 ? null : tiles[i];
    }

    @Override
    public int getLightBrightnessForSkyBlocks(int x, int y, int z, int minimum) {
        return 0xf000f0;
    }

    @Override
    public int isBlockProvidingPowerTo(int x, int y, int z, int side) {
        return 0;
    }

    @Override
    public boolean isAirBlock(int x, int y, int z) {
        return state(x, y, z) == AIR;
    }

    @Override
    public BiomeGenBase getBiomeGenForCoords(int x, int z) {
        return BiomeGenBase.plains;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public boolean extendedLevelsInChunkCache() {
        return false;
    }

    @Override
    public boolean isSideSolid(int x, int y, int z, ForgeDirection side, boolean fallback) {
        return index(x, y, z) < 0 ? fallback : getBlock(x, y, z).isSideSolid(this, x, y, z, side);
    }
}
