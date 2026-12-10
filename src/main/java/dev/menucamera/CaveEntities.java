package dev.menucamera;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

public class CaveEntities {

    private static final ResourceLocation TEXTURE = CaveScene.texture("entities");
    private static final int CHANNELS = 15; // 3x4 world transform followed by sampled RGB lighting.

    private final int duration, intervals;
    private final ByteBuffer[] groups;
    private final float[] tracks;
    private final float[] transform = new float[CHANNELS];

    CaveEntities() throws IOException {
        try (DataInputStream input = CaveScene.open("actors")) {
            duration = input.readInt();
            intervals = input.readInt();
            groups = new ByteBuffer[input.readInt()];
            for (int i = 0; i < groups.length; i++) {
                byte[] vertices = new byte[input.readInt() * 24];
                input.readFully(vertices);
                groups[i] = ByteBuffer.wrap(vertices)
                    .order(ByteOrder.LITTLE_ENDIAN);
            }
            tracks = new float[(intervals + 1) * groups.length * CHANNELS];
            byte[] chunk = new byte[8192];
            FloatBuffer samples = ByteBuffer.wrap(chunk)
                .order(ByteOrder.BIG_ENDIAN)
                .asFloatBuffer();
            for (int offset = 0; offset < tracks.length;) {
                int count = Math.min(samples.capacity(), tracks.length - offset);
                input.readFully(chunk, 0, count * Float.BYTES);
                samples.position(0);
                samples.get(tracks, offset, count);
                offset += count;
            }
        }
    }

    void draw(TextureManager textures, long elapsed) {
        textures.bindTexture(TEXTURE);
        double time = (elapsed % duration) * (double) intervals / duration;
        int frame = (int) time;
        float fraction = (float) (time - frame);
        int stride = groups.length * CHANNELS;
        int offset = frame * stride;
        Tessellator builder = Tessellator.instance;
        builder.startDrawingQuads();
        for (ByteBuffer vertices : groups) {
            for (int j = 0; j < CHANNELS; j++) {
                float a = tracks[offset + j];
                transform[j] = a + (tracks[offset + stride + j] - a) * fraction;
            }
            for (int i = 0; i < vertices.limit(); i += 24) {
                float x = vertices.getFloat(i), y = vertices.getFloat(i + 4), z = vertices.getFloat(i + 8);
                float shade = (vertices.get(i + 20) & 255) / 255f;
                builder.setColorOpaque_F(shade * transform[12], shade * transform[13], shade * transform[14]);
                builder.addVertexWithUV(
                    transform[0] * x + transform[1] * y + transform[2] * z + transform[3],
                    transform[4] * x + transform[5] * y + transform[6] * z + transform[7],
                    transform[8] * x + transform[9] * y + transform[10] * z + transform[11],
                    vertices.getFloat(i + 12),
                    vertices.getFloat(i + 16));
            }
            offset += CHANNELS;
        }
        builder.draw();
    }
}
