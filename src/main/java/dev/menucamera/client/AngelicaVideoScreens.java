package dev.menucamera.client;

public class AngelicaVideoScreens extends ClassValue<Boolean> {

    @Override
    protected Boolean computeValue(Class<?> type) {
        return switch (type.getName()) {
            case "me.flashyreese.mods.reeses_sodium_options.client.gui.ReeseSodiumVideoOptionsScreen", "me.jellysquid.mods.sodium.client.gui.SodiumOptionsGUI", "net.coderbot.iris.gui.screen.ShaderPackScreen", "com.gtnewhorizons.angelica.client.gui.AtlasPackScreen", "com.gtnewhorizons.angelica.client.gui.DynamicLightsEntityScreen", "com.gtnewhorizons.angelica.client.gui.FontConfigScreen", "com.gtnewhorizons.angelica.debug.screen.DebugOptionsScreen" -> true;
            default -> type.getSuperclass() != null && get(type.getSuperclass());
        };
    }
}
