package dev.menucamera.mixin;

import dev.menucamera.MenuBackground;
import dev.menucamera.MenuEntrance;
import dev.menucamera.ScreenCameraState;
import dev.menucamera.api.CameraTransition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Screen.class)
abstract class ScreenMixin implements ScreenCameraState {
    @Unique
    private CameraTransition menuCamera$tab;

    @Override
    public CameraTransition menuCamera$getTab() {
        return menuCamera$tab;
    }

    @Override
    public void menuCamera$setTab(CameraTransition transition) {
        menuCamera$tab = transition;
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void waitForEntrance(int key, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof TitleScreen && !MenuEntrance.acceptsInput(MenuBackground.openingElapsed())) {
            cir.setReturnValue(true);
        }
    }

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
