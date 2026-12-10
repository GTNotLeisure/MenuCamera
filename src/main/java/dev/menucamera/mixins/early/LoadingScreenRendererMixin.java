package dev.menucamera.mixins.early;

import net.minecraft.client.LoadingScreenRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.menucamera.client.ClientHooks;

@Mixin(LoadingScreenRenderer.class)
public abstract class LoadingScreenRendererMixin {

    @ModifyArg(
        method = "<init>",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/shader/Framebuffer;<init>(IIZ)V"),
        index = 2)
    private boolean menuCamera$allocateDepth(boolean depth) {
        return true;
    }

    @Inject(
        method = "setLoadingProgress",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/Tessellator;draw()I",
            ordinal = 0,
            shift = At.Shift.AFTER))
    private void menuCamera$drawTravel(int progress, CallbackInfo ci) {
        if (ClientHooks.canDrawLoading()) {
            Minecraft mc = Minecraft.getMinecraft();
            ScaledResolution scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
            ClientHooks.drawTravel(scale.getScaledWidth(), scale.getScaledHeight());
        }
    }
}
