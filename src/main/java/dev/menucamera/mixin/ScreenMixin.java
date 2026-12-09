package dev.menucamera.mixin;

import dev.menucamera.MenuBackground;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class ScreenMixin {
    @Inject(method = "renderWithTooltip", at = @At("HEAD"))
    private void cameraBegin(GuiGraphics g, int x, int y, float delta, CallbackInfo ci) {
        MenuBackground.begin((Screen) (Object) this, g);
    }

    @Inject(method = "renderWithTooltip", at = @At("RETURN"))
    private void cameraEnd(GuiGraphics g, int x, int y, float delta, CallbackInfo ci) {
        MenuBackground.end();
    }

    @Inject(method = {"renderBackground", "renderDirtBackground"}, at = @At("HEAD"), cancellable = true)
    private void keepScene(GuiGraphics g, CallbackInfo ci) {
        if (MenuBackground.active()) ci.cancel();
    }
}
