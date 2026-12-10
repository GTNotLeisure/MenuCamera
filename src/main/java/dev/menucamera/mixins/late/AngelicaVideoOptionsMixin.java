package dev.menucamera.mixins.late;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import dev.menucamera.client.VideoOptionsScreen;

@Pseudo
@Mixin(
    targets = { "me.flashyreese.mods.reeses_sodium_options.client.gui.ReeseSodiumVideoOptionsScreen",
        "me.jellysquid.mods.sodium.client.gui.SodiumOptionsGUI", "net.coderbot.iris.gui.screen.ShaderPackScreen",
        "com.gtnewhorizons.angelica.client.gui.AtlasPackScreen",
        "com.gtnewhorizons.angelica.client.gui.DynamicLightsEntityScreen",
        "com.gtnewhorizons.angelica.client.gui.FontConfigScreen",
        "com.gtnewhorizons.angelica.debug.screen.DebugOptionsScreen" },
    remap = false)
public abstract class AngelicaVideoOptionsMixin implements VideoOptionsScreen {
}
