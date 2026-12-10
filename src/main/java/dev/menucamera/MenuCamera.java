package dev.menucamera;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

@Mod(
    modid = MenuCamera.MOD_ID,
    name = MenuCamera.NAME,
    version = Tags.VERSION,
    acceptedMinecraftVersions = "[1.7.10]",
    acceptableRemoteVersions = "*",
    dependencies = "required-after:gtnhlib@[0.11.54,)",
    guiFactory = "dev.menucamera.config.MenuGuiFactory")
public final class MenuCamera {

    public static final String MOD_ID = "menu_camera";
    public static final String NAME = "Menu Camera";

    @SidedProxy(clientSide = "dev.menucamera.client.ClientProxy", serverSide = "dev.menucamera.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        proxy.preInit();
    }
}
