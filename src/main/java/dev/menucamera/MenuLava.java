package dev.menucamera;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;

final class MenuLava implements AutoCloseable {
    private static final MethodHandle MARK_VISIBLE = findVisibilityHook();
    private static final long TICK_NANOS = 50_000_000L;
    private final TextureAtlas atlas;
    private final List<Animation> animations = new ArrayList<>(2);
    private long lastTick = Long.MIN_VALUE;

    MenuLava(Minecraft mc) {
        atlas = (TextureAtlas) mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS);
        for (String name : List.of("block/lava_flow", "block/lava_still")) {
            var sprite = atlas.getSprite(new ResourceLocation("minecraft", name));
            var ticker = sprite.createTicker();
            if (ticker != null) animations.add(new Animation(sprite, ticker));
        }
    }

    void tick(long now) {
        if (animations.isEmpty()) return;
        long tick = Math.floorDiv(now, TICK_NANOS);
        if (lastTick == tick) return;
        lastTick = tick;
        atlas.bind();
        for (Animation animation : animations) {
            if (MARK_VISIBLE != null) {
                try {
                    MARK_VISIBLE.invokeExact(animation.sprite());
                } catch (Throwable error) {
                    throw new IllegalStateException("Could not mark menu lava visible", error);
                }
            }
            animation.ticker().tickAndUpload();
        }
    }

    private static MethodHandle findVisibilityHook() {
        if (!FabricLoader.getInstance().isModLoaded("sodium")) return null;
        try {
            return MethodHandles.publicLookup().findStatic(
                    Class.forName("me.jellysquid.mods.sodium.client.render.texture.SpriteUtil"), "markSpriteActive",
                    MethodType.methodType(void.class, TextureAtlasSprite.class));
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    @Override
    public void close() {
        for (Animation animation : animations) animation.ticker().close();
    }

    private record Animation(TextureAtlasSprite sprite, TextureAtlasSprite.Ticker ticker) {}
}
