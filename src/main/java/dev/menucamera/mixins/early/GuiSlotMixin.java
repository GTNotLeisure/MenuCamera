package dev.menucamera.mixins.early;

import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.renderer.Tessellator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import dev.menucamera.client.ClientHooks;

@Mixin(value = GuiSlot.class, remap = false)
abstract class GuiSlotMixin {

    @Invoker("drawBackground")
    protected abstract void menuCamera$drawBackground();

    @Invoker("drawContainerBackground")
    protected abstract void menuCamera$drawContainerBackground(Tessellator tessellator);

    @Invoker("overlayBackground")
    protected abstract void menuCamera$overlayBackground(int top, int bottom, int start, int alpha);

    @Redirect(
        method = "drawScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiSlot;drawBackground()V"))
    private void menuCamera$listBackground(GuiSlot list) {
        if (!ClientHooks.hidesBackground()) ((GuiSlotMixin) (Object) list).menuCamera$drawBackground();
    }

    @Redirect(
        method = "drawScreen",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiSlot;drawContainerBackground(Lnet/minecraft/client/renderer/Tessellator;)V"))
    private void menuCamera$listContainer(GuiSlot list, Tessellator tessellator) {
        if (!ClientHooks.hidesBackground())
            ((GuiSlotMixin) (Object) list).menuCamera$drawContainerBackground(tessellator);
    }

    @Redirect(
        method = "drawScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiSlot;overlayBackground(IIII)V"))
    private void menuCamera$listOverlay(GuiSlot list, int top, int bottom, int start, int alpha) {
        if (!ClientHooks.hidesBackground())
            ((GuiSlotMixin) (Object) list).menuCamera$overlayBackground(top, bottom, start, alpha);
    }
}
