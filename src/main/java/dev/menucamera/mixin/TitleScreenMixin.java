package dev.menucamera.mixin;

import dev.menucamera.AnimatedTitle;
import dev.menucamera.MenuBackground;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
abstract class TitleScreenMixin {
    @Shadow
    private long fadeInStart;
    @Shadow
    private boolean fading;

    @Inject(method = "render", at = @At("HEAD"))
    private void timeVanillaFade(GuiGraphics graphics, int x, int y, float delta, CallbackInfo ci) {
        long elapsed = MenuBackground.openingElapsed();
        if (fading && elapsed >= 0) {
            double progress = Math.max(0, Math.min(1, Math.exp(elapsed / 1000.0 - 4) * 10 - .2));
            // Vanilla uses the second second of its startup timer for widget opacity.
            fadeInStart = Util.getMillis() - 1000 - Math.round(progress * 1000);
        }
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIFFIIII)V"))
    private void keepCaveBackground(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height,
                                    float u, float v, int regionWidth, int regionHeight, int textureWidth, int textureHeight) {
        if (!MenuBackground.active()) {
            graphics.blit(texture, x, y, width, height, u, v, regionWidth, regionHeight, textureWidth, textureHeight);
        }
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/LogoRenderer;renderLogo(Lnet/minecraft/client/gui/GuiGraphics;IF)V"))
    private void animateLogo(LogoRenderer logo, GuiGraphics graphics, int width, float alpha) {
        if (!MenuBackground.active() || !AnimatedTitle.draw(graphics, width, MenuBackground.openingElapsed())) {
            logo.renderLogo(graphics, width, alpha);
        }
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/SplashRenderer;render(Lnet/minecraft/client/gui/GuiGraphics;ILnet/minecraft/client/gui/Font;I)V"))
    private void animateSplash(SplashRenderer splash, GuiGraphics graphics, int width, Font font, int alpha) {
        if (!MenuBackground.active()) {
            splash.render(graphics, width, font, alpha);
            return;
        }
        float scale = AnimatedTitle.decorationScale(MenuBackground.openingElapsed(), 2900);
        if (scale <= 0) return;
        graphics.pose().pushPose();
        try {
            // The vanilla-theme modern splash widget starts at logo center + 93, y = 60.
            float centerX = width / 2f + 93.5f;
            float centerY = 60.5f;
            graphics.pose().translate(centerX, centerY, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.pose().translate(-centerX, -centerY, 0);
            graphics.pose().translate(-29.5f, centerY + font.lineHeight / 2f - 69, 0);
            splash.render(graphics, width, font, alpha);
        } finally {
            graphics.pose().popPose();
        }
    }
}
