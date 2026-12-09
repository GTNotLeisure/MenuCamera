package dev.menucamera.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.menucamera.MenuBackground;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ReceivingLevelScreen.class)
abstract class ReceivingLevelScreenMixin {
    @Shadow
    private boolean oneTickSkipped;

    @Inject(method = "loadingPacketsReceived", at = @At("HEAD"))
    private void checkTerrainOnNextTick(CallbackInfo ci) {
        oneTickSkipped = true;
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/ReceivingLevelScreen;renderDirtBackground(Lnet/minecraft/client/gui/GuiGraphics;)V"))
    private void showTerrain(ReceivingLevelScreen screen, GuiGraphics graphics, Operation<Void> original) {
        if (MenuBackground.showingTerrain()) {
            graphics.fillGradient(0, 0, screen.width, screen.height, 0xc0101010, 0xd0101010);
        } else {
            original.call(screen, graphics);
        }
    }
}
