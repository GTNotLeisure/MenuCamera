package dev.menucamera.mixins.early;

import net.minecraft.client.gui.GuiMainMenu;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import dev.menucamera.AnimatedTitle;
import dev.menucamera.MenuBackground;

@Mixin(GuiMainMenu.class)
abstract class GuiMainMenuMixin {

    @Inject(method = "renderSkybox", at = @At("HEAD"), cancellable = true)
    private void menuCamera$skipPanorama(int x, int y, float delta, CallbackInfo ci) {
        if (MenuBackground.active()) ci.cancel();
    }

    @WrapWithCondition(
        method = "drawScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiMainMenu;drawGradientRect(IIIIII)V"))
    private boolean menuCamera$skipGradient(GuiMainMenu screen, int x, int y, int w, int h, int a, int b) {
        return !MenuBackground.active();
    }

    @WrapWithCondition(
        method = "drawScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiMainMenu;drawTexturedModalRect(IIIIII)V"))
    private boolean menuCamera$skipLogo(GuiMainMenu screen, int x, int y, int u, int v, int w, int h) {
        return !MenuBackground.active();
    }

    @Inject(
        method = "drawScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/Tessellator;setColorOpaque_I(I)V"))
    private void menuCamera$drawTitle(int x, int y, float delta, CallbackInfo ci) {
        if (MenuBackground.active()) {
            AnimatedTitle.draw(((GuiMainMenu) (Object) this).width, MenuBackground.openingElapsed());
        }
    }

    @ModifyArg(
        method = "drawScreen",
        at = @At(value = "INVOKE", remap = false, target = "Lorg/lwjgl/opengl/GL11;glTranslatef(FFF)V"),
        index = 1)
    private float menuCamera$splashHeight(float y) {
        return MenuBackground.active() ? 64.5f : y;
    }

    @Inject(
        method = "drawScreen",
        at = @At(value = "INVOKE", remap = false, target = "Lorg/lwjgl/opengl/GL11;glScalef(FFF)V"))
    private void menuCamera$animateSplash(int x, int y, float delta, CallbackInfo ci) {
        if (MenuBackground.active()) {
            float scale = AnimatedTitle.decorationScale(MenuBackground.openingElapsed(), 2900);
            GL11.glScalef(scale, scale, 1);
        }
    }
}
