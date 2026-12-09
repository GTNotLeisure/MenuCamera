package dev.menucamera.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.menucamera.AnimatedTitle;
import dev.menucamera.MenuBackground;
import dev.menucamera.MenuEntrance;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(TitleScreen.class)
abstract class TitleScreenMixin {
    @WrapMethod(method = "render")
    private void animateEntrance(GuiGraphics graphics, int x, int y, float delta, Operation<Void> original) {
        if (!MenuBackground.active()) {
            original.call(graphics, x, y, delta);
            return;
        }
        var screen = (TitleScreen) (Object) this;
        var entrance = MenuBackground.titleEntrance();
        if (entrance == MenuEntrance.IDENTITY) {
            original.call(graphics, x, y, delta);
            return;
        }
        long elapsed = MenuBackground.openingElapsed();
        var transform = entrance.matrix(screen.width, screen.height);
        var mouse = entrance.mouse(x, y, transform);
        boolean acceptsInput = MenuEntrance.acceptsInput(elapsed);
        graphics.pose().pushPose();
        try {
            graphics.pose().mulPoseMatrix(transform);
            original.call(graphics, acceptsInput ? (int) mouse.x : -1, acceptsInput ? (int) mouse.y : -1, delta);
        } finally {
            graphics.pose().popPose();
            graphics.setColor(1, 1, 1, 1);
        }
    }

    @ModifyVariable(method = "render", at = @At("STORE"), ordinal = 2)
    private float entranceOpacity(float alpha) {
        // The stored UI alpha feeds the logo, controls, splash and footer.
        return MenuBackground.active() && MenuBackground.openingElapsed() >= 0 ? MenuBackground.titleEntrance().alpha() : alpha;
    }

    @WrapMethod(method = "mouseClicked")
    private boolean clickEntrance(double x, double y, int button, Operation<Boolean> original) {
        long elapsed = MenuBackground.openingElapsed();
        if (!MenuEntrance.acceptsInput(elapsed)) return true;
        if (elapsed < 0) return original.call(x, y, button);
        var screen = (TitleScreen) (Object) this;
        var mouse = MenuBackground.titleEntrance().mouse(x, y, screen.width, screen.height);
        return original.call((double) mouse.x, (double) mouse.y, button);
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
        if (!MenuBackground.active() || !AnimatedTitle.draw(graphics, width, MenuBackground.openingElapsed(), alpha)) {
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
