package dev.menucamera.core;

import org.jetbrains.annotations.NotNull;

import com.gtnewhorizon.gtnhmixins.builders.IMixins;
import com.gtnewhorizon.gtnhmixins.builders.MixinBuilder;

import dev.menucamera.common.integration.Mods;

public enum Mixins implements IMixins {

    MENU_CAMERA(new MixinBuilder()
        .addClientMixins(
            "MinecraftMixin",
            "EntityRendererMixin",
            "GuiScreenMixin",
            "GuiMainMenuMixin",
            "GuiSlotMixin",
            "GuiScrollingListMixin",
            "LoadingScreenRendererMixin")
        .setPhase(Phase.EARLY)),
    CUSTOM_MAIN_MENU(new MixinBuilder().addClientMixins("GuiCustomMixin")
        .addRequiredMod(Mods.CustomMainMenu)
        .setPhase(Phase.LATE)),
    ANGELICA(new MixinBuilder().addClientMixins("AngelicaVideoOptionsMixin")
        .addRequiredMod(Mods.Angelica)
        .setPhase(Phase.LATE)),
    ET_FUTURUM(new MixinBuilder().addClientMixins("LoadingScreenBackgroundMixin")
        .addRequiredMod(Mods.EtFuturum)
        .setPhase(Phase.LATE)),
    CREDITS(new MixinBuilder().addClientMixins("CreditsScreenMixin")
        .addRequiredMod(Mods.Credits)
        .setPhase(Phase.LATE));

    private final MixinBuilder builder;

    Mixins(MixinBuilder builder) {
        this.builder = builder;
    }

    @Override
    public @NotNull MixinBuilder getBuilder() {
        return builder;
    }
}
