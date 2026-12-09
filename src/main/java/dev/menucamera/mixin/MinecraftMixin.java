package dev.menucamera.mixin;

import dev.menucamera.MenuBackground;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "getFramerateLimit", at = @At("HEAD"), cancellable = true)
    private void useConfiguredMenuFramerate(CallbackInfoReturnable<Integer> callback) {
        Minecraft minecraft = (Minecraft) (Object) this;
        if (MenuBackground.usesScene(minecraft)) {
            callback.setReturnValue(minecraft.getWindow().getFramerateLimit());
        }
    }
}
