package dev.menucamera.mixins.late;

import net.minecraft.client.gui.GuiScreen;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import dev.menucamera.MenuBackground;
import dev.menucamera.client.ClientHooks;
import dev.menucamera.client.CustomTitle;
import lumien.custommainmenu.configuration.GuiConfig;
import lumien.custommainmenu.gui.GuiCustom;

@Mixin(GuiCustom.class)
abstract class GuiCustomMixin implements CustomTitle {

    @Shadow(remap = false)
    @Final
    public GuiConfig guiConfig;

    @Unique
    private boolean menuCamera$masked;

    @Unique
    public boolean menuCamera$isRoot() {
        return guiConfig != null && "mainmenu".equals(guiConfig.name);
    }

    // The menu also draws an immediate-mode black quad, or gradients over its panorama.
    @Inject(method = "drawScreen(IIF)V", at = @At("HEAD"))
    private void menuCamera$beginBackdrop(int x, int y, float delta, CallbackInfo ci) {
        menuCamera$masked = MenuBackground.active() && ClientHooks.isTitle((GuiScreen) (Object) this);
        if (menuCamera$masked) {
            GL11.glPushAttrib(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            GL11.glColorMask(false, false, false, false);
            GL11.glDepthMask(false);
        }
    }

    @WrapWithCondition(
        method = "drawScreen(IIF)V",
        at = @At(value = "INVOKE", target = "Llumien/custommainmenu/gui/GuiCustom;renderSkybox(IIF)V", remap = false))
    private boolean menuCamera$skipSkybox(@Coerce Object screen, int x, int y, float delta) {
        return !menuCamera$masked;
    }

    @Inject(
        method = "drawScreen(IIF)V",
        at = @At(
            value = "FIELD",
            target = "Llumien/custommainmenu/configuration/GuiConfig;background:Llumien/custommainmenu/configuration/elements/Background;",
            remap = false))
    private void menuCamera$endBackdrop(int x, int y, float delta, CallbackInfo ci) {
        if (menuCamera$masked) GL11.glPopAttrib();
    }

    @WrapWithCondition(
        method = "drawScreen(IIF)V",
        at = @At(
            value = "INVOKE",
            target = "Llumien/custommainmenu/gui/GuiCustom;drawBackground(Llumien/custommainmenu/configuration/elements/Background$MODE;)V",
            remap = false))
    private boolean menuCamera$skipBackground(@Coerce Object screen, @Coerce Object mode) {
        return !menuCamera$masked;
    }
}
