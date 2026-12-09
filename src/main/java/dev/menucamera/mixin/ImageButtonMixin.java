package dev.menucamera.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.menucamera.MenuBackground;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ImageButton.class)
abstract class ImageButtonMixin {
    @WrapMethod(method = "renderWidget")
    private void fadeIcon(GuiGraphics graphics, int x, int y, float delta, Operation<Void> original) {
        float alpha = MenuBackground.titleEntrance().alpha();
        if (!MenuBackground.active() || alpha >= 1) {
            original.call(graphics, x, y, delta);
            return;
        }
        float[] color = RenderSystem.getShaderColor();
        float red = color[0], green = color[1], blue = color[2], previousAlpha = color[3];
        RenderSystem.enableBlend();
        graphics.setColor(red, green, blue, previousAlpha * alpha);
        try {
            original.call(graphics, x, y, delta);
        } finally {
            graphics.setColor(red, green, blue, previousAlpha);
        }
    }
}
