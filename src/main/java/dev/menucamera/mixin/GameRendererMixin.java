package dev.menucamera.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.menucamera.MenuBackground;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Overlay;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private void menuCamera$renderLoadingTransition(Overlay overlay, GuiGraphics graphics, int x, int y, float delta,
                                                    Operation<Void> original) {
        // Keep completion callbacks running while the camera draws over the loading overlay.
        original.call(overlay, graphics, x, y, delta);
        if (!(minecraft.screen instanceof TitleScreen title)) return;
        if (MenuBackground.canStartOpening()) MenuBackground.startOpening(minecraft, graphics);
        if (MenuBackground.openingElapsed() >= 0 && !MenuBackground.drawOpening(title, graphics, x, y, delta)) {
            MenuBackground.finishOpening();
        }
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;renderWithTooltip(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private void menuCamera$continueOpening(Screen screen, GuiGraphics graphics, int x, int y, float delta,
                                            Operation<Void> original) {
        if (MenuBackground.openingElapsed() >= 0) {
            if (screen instanceof TitleScreen title && MenuBackground.drawOpening(title, graphics, x, y, delta)) return;
            MenuBackground.finishOpening();
        }
        original.call(screen, graphics, x, y, delta);
    }
}
