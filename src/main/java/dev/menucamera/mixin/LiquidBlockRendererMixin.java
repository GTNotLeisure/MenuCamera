package dev.menucamera.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.menucamera.CaveBlockView;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LiquidBlockRenderer.class)
abstract class LiquidBlockRendererMixin {
    // Before joining a world, the client's lava tag has no server-provided entries.
    @ModifyExpressionValue(method = "tesselate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean menuCamera$recognizeCaveLava(boolean tagged, BlockAndTintGetter view, BlockPos pos,
                                                 VertexConsumer vertices, BlockState block, FluidState fluid) {
        return tagged || (view instanceof CaveBlockView && Fluids.LAVA.isSame(fluid.getType()));
    }
}
