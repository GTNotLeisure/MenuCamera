package dev.menucamera.mixin;

import dev.menucamera.MenuBackground;
import net.minecraft.client.renderer.PanoramaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PanoramaRenderer.class)
abstract class PanoramaMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void keepScene(float delta, float alpha, CallbackInfo ci) {
        if (MenuBackground.active()) ci.cancel();
    }
}
