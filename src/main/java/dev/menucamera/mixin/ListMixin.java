package dev.menucamera.mixin;

import dev.menucamera.MenuBackground;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractSelectionList.class)
abstract class ListMixin {
    @Shadow
    private boolean renderBackground;
    @Shadow
    private boolean renderTopAndBottom;

    @Redirect(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/components/AbstractSelectionList;renderBackground:Z"))
    private boolean keepListScene(AbstractSelectionList<?> list) {
        return renderBackground && !MenuBackground.active();
    }

    @Redirect(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/components/AbstractSelectionList;renderTopAndBottom:Z"))
    private boolean keepMargins(AbstractSelectionList<?> list) {
        return renderTopAndBottom && !MenuBackground.active();
    }
}
