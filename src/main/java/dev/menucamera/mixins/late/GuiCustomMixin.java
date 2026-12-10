package dev.menucamera.mixins.late;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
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

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import dev.menucamera.MenuBackground;
import dev.menucamera.client.ClientHooks;
import dev.menucamera.client.CustomTitle;
import dev.menucamera.config.MenuConfig;
import lumien.custommainmenu.configuration.GuiConfig;
import lumien.custommainmenu.configuration.elements.Background;
import lumien.custommainmenu.configuration.elements.Button;
import lumien.custommainmenu.configuration.elements.Image;
import lumien.custommainmenu.configuration.elements.Text;
import lumien.custommainmenu.gui.GuiCustom;
import lumien.custommainmenu.lib.texts.IText;
import lumien.custommainmenu.lib.texts.TextString;
import lumien.custommainmenu.lib.texts.TextTranslatable;
import lumien.custommainmenu.lib.textures.TextureResourceLocation;

@Mixin(GuiCustom.class)
public abstract class GuiCustomMixin implements CustomTitle {

    @Shadow(remap = false)
    @Final
    public GuiConfig guiConfig;

    @Unique
    private boolean menuCamera$masked;

    @Unique
    public boolean menuCamera$isRoot() {
        return guiConfig != null && "mainmenu".equals(guiConfig.name);
    }

    @Override
    @Unique
    public void menuCamera$prepareText() {
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(0, 0, 0, 0);
            for (Button button : guiConfig.customButtons) menuCamera$prepareGlyphs(font, button.text);
            for (Text label : guiConfig.customTexts) menuCamera$prepareGlyphs(font, label.text);
        } finally {
            GL11.glPopAttrib();
        }
    }

    @Unique
    private static void menuCamera$prepareGlyphs(FontRenderer font, IText text) {
        if (text instanceof TextString || text instanceof TextTranslatable) {
            font.drawString(text.get(), 0, 0, 0xFFFFFF);
        }
    }

    @Inject(method = "initGui", at = @At("RETURN"))
    private void menuCamera$prepareForeground(CallbackInfo ci) {
        if (!MenuConfig.overrideCustomMainMenu || !menuCamera$isRoot()) return;
        GL11.glPushAttrib(GL11.GL_TEXTURE_BIT);
        try {
            for (Image image : guiConfig.customImages) {
                if (!image.ichBinEineSlideshow && image.image instanceof TextureResourceLocation texture)
                    texture.bind();
            }
            for (Button button : guiConfig.customButtons) {
                if (button.texture instanceof TextureResourceLocation texture) texture.bind();
            }
        } finally {
            GL11.glPopAttrib();
        }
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

    @ModifyExpressionValue(
        method = "drawScreen(IIF)V",
        at = @At(
            value = "FIELD",
            target = "Llumien/custommainmenu/configuration/GuiConfig;background:Llumien/custommainmenu/configuration/elements/Background;",
            remap = false))
    private Background menuCamera$endBackdrop(Background background) {
        if (!menuCamera$masked) return background;
        GL11.glPopAttrib();
        return null;
    }
}
