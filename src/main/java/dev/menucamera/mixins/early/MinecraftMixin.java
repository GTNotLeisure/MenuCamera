package dev.menucamera.mixins.early;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.menucamera.client.ClientHooks;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {

    @Inject(
        method = "startGame",
        at = @At(
            value = "INVOKE",
            remap = false,
            target = "Lcpw/mods/fml/client/FMLClientHandler;onInitializationComplete()V",
            shift = At.Shift.AFTER))
    private void menuCamera$captureFinalSplash(CallbackInfo ci) {
        ClientHooks.loadingFinished();
    }

    @Inject(method = "getLimitFramerate", at = @At("HEAD"), cancellable = true)
    private void menuCamera$menuFrameRate(CallbackInfoReturnable<Integer> cir) {
        Minecraft mc = (Minecraft) (Object) this;
        if (mc.theWorld == null && ClientHooks.hasScene(mc.currentScreen)) {
            cir.setReturnValue(mc.gameSettings.limitFramerate);
        }
    }
}
