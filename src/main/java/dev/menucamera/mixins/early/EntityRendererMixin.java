package dev.menucamera.mixins.early;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.EntityRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import dev.menucamera.client.ClientHooks;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {

    @WrapOperation(
        method = "updateCameraAndRender",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;drawScreen(IIF)V"))
    private void menuCamera$drawScreen(GuiScreen screen, int x, int y, float delta, Operation<Void> original) {
        ClientHooks.drawScreen(screen, x, y, (mx, my) -> original.call(screen, mx, my, delta));
    }
}
