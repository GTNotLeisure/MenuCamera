package dev.menucamera.mixin;

import dev.menucamera.MenuBackground;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingOverlay.class)
abstract class LoadingOverlayMixin {
    @Shadow
    @Final
    private Minecraft minecraft;
    @Shadow
    @Final
    private boolean fadeIn;
    @Shadow
    private long fadeOutStart;
    @Unique
    private boolean menuCamera$playing;

    @Inject(method = "render", at = @At("TAIL"))
    private void captureCompletedSplash(GuiGraphics graphics, int x, int y, float delta, CallbackInfo ci) {
        // Vanilla sets fadeOutStart only after its completion callback and before the first fade frame.
        if (!fadeIn && !menuCamera$playing && fadeOutStart >= 0 && minecraft.screen instanceof TitleScreen)
            menuCamera$playing = MenuBackground.startOpening(minecraft, graphics);
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void flyFromSplash(GuiGraphics graphics, int x, int y, float delta, CallbackInfo ci) {
        if (!menuCamera$playing) return;
        if (minecraft.screen instanceof TitleScreen title && MenuBackground.drawOpening(title, graphics, x, y, delta)) {
            ci.cancel();
            return;
        }
        menuCamera$playing = false;
        MenuBackground.finishOpening();
        minecraft.setOverlay(null);
        if (minecraft.screen != null) minecraft.screen.renderWithTooltip(graphics, x, y, delta);
        ci.cancel();
    }
}
