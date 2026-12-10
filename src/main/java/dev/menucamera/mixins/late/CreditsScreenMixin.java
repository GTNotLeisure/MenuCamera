package dev.menucamera.mixins.late;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import dev.menucamera.CameraPath.View;
import dev.menucamera.client.ClientHooks;

@Pseudo
@Mixin(targets = "net.noiraude.gtnhcredits.client.gui.credits.CreditsScreen", remap = false)
public abstract class CreditsScreenMixin {

    @WrapMethod(method = "drawScreen()V", require = 0)
    private void menuCamera$drawCredits(Operation<Void> original) {
        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen screen = mc.currentScreen;
        if (mc.theWorld != null || screen == null) {
            original.call();
            return;
        }
        ClientHooks.drawScreen(screen, 0, 0, (x, y) -> original.call(), View.CREDITS);
    }
}
