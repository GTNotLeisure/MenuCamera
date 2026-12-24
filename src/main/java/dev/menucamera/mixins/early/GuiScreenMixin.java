package dev.menucamera.mixins.early;

import net.minecraft.client.gui.GuiScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import dev.menucamera.MenuBackground;
import dev.menucamera.ScreenCameraState;
import dev.menucamera.api.CameraTransition;
import dev.menucamera.client.ClientHooks;

@Mixin(GuiScreen.class)
abstract class GuiScreenMixin implements ScreenCameraState {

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

    @Inject(method = { "drawWorldBackground", "drawBackground" }, at = @At("HEAD"), cancellable = true)
    private void menuCamera$keepScene(int tint, CallbackInfo ci) {
        if (ClientHooks.hidesBackground()) ci.cancel();
    }

    @Inject(method = { "handleMouseInput", "handleKeyboardInput" }, at = @At("HEAD"), cancellable = true)
    private void menuCamera$waitForEntrance(CallbackInfo ci) {
        if (ClientHooks.blockInput((GuiScreen) (Object) this)) ci.cancel();
    }

    @ModifyArgs(
        method = "handleMouseInput",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;mouseClicked(III)V"))
    private void menuCamera$click(Args args) {
        menuCamera$adjust(args);
    }

    @ModifyArgs(
        method = "handleMouseInput",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;mouseMovedOrUp(III)V"))
    private void menuCamera$release(Args args) {
        menuCamera$adjust(args);
    }

    @ModifyArgs(
        method = "handleMouseInput",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;mouseClickMove(IIIJ)V"))
    private void menuCamera$drag(Args args) {
        menuCamera$adjust(args);
    }

    @Unique
    private void menuCamera$adjust(Args args) {
        GuiScreen screen = (GuiScreen) (Object) this;
        if (!ClientHooks.transformingInput(screen)) return;
        int mouseX = args.get(0);
        int mouseY = args.get(1);
        float[] p = MenuBackground.titleEntrance()
            .mouse(mouseX, mouseY, screen.width, screen.height);
        args.set(0, (int) p[0]);
        args.set(1, (int) p[1]);
    }
}
