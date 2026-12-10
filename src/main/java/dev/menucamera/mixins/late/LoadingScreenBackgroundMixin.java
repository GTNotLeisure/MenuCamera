package dev.menucamera.mixins.late;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.menucamera.client.ClientHooks;

@Pseudo
@Mixin(targets = "ganymedes01.etfuturum.client.loading.LoadingScreenBackgroundRenderer", remap = false)
public abstract class LoadingScreenBackgroundMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void menuCamera$drawBackground(Minecraft mc, int width, int height, CallbackInfo ci) {
        if (ClientHooks.hidesBackground() || ClientHooks.drawTravel(width, height)) ci.cancel();
    }
}
