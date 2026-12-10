package dev.menucamera.mixins.early;

import net.minecraft.client.gui.GuiSlot;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import dev.menucamera.client.ClientHooks;

@Mixin(GuiSlot.class)
public abstract class GuiSlotMixin {

    @WrapWithCondition(
        method = "drawScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiSlot;drawBackground()V"))
    private boolean menuCamera$listBackground(GuiSlot list) {
        return !ClientHooks.hidesBackground();
    }

    @Inject(method = "drawContainerBackground", at = @At("HEAD"), cancellable = true, remap = false)
    private void menuCamera$container(CallbackInfo ci) {
        if (ClientHooks.hidesBackground()) ci.cancel();
    }

    @Inject(method = "overlayBackground", at = @At("HEAD"), cancellable = true)
    private void menuCamera$edges(CallbackInfo ci) {
        if (ClientHooks.hidesBackground()) ci.cancel();
    }
}
