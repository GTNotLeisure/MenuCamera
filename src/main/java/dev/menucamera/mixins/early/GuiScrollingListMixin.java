package dev.menucamera.mixins.early;

import net.minecraft.client.renderer.Tessellator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.gtnewhorizon.gtnhlib.client.renderer.TessellatorManager;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import cpw.mods.fml.client.GuiScrollingList;
import dev.menucamera.client.ClientHooks;

@Mixin(GuiScrollingList.class)
public abstract class GuiScrollingListMixin {

    @WrapOperation(
        method = "drawScreen",
        remap = false,
        slice = @Slice(
            from = @At(
                value = "FIELD",
                target = "Lnet/minecraft/client/gui/Gui;optionsBackground:Lnet/minecraft/util/ResourceLocation;",
                remap = true)),
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/Tessellator;draw()I",
            ordinal = 0,
            remap = true))
    private int menuCamera$listDirt(Tessellator mesh, Operation<Integer> original) {
        if (!ClientHooks.hidesBackground()) return original.call(mesh);
        TessellatorManager.discardTessellator(mesh);
        return 0;
    }

    @Inject(method = "overlayBackground", at = @At("HEAD"), cancellable = true, remap = false)
    private void menuCamera$edges(CallbackInfo ci) {
        if (ClientHooks.hidesBackground()) ci.cancel();
    }
}
