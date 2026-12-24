package dev.menucamera.config;

import com.gtnewhorizon.gtnhlib.config.Config;

import dev.menucamera.MenuCamera;

@Config(modid = MenuCamera.MOD_ID)
@Config.LangKeyPattern(pattern = "menu_camera.config.%cat.%field", fullyQualified = true)
public class MenuConfig {

    @Config.Comment("Use the animated Menu Camera main menu when CustomMainMenu is installed.")
    @Config.DefaultBoolean(true)
    public static boolean overrideCustomMainMenu = true;

    @Config.Comment("normal_cave.schem, gtnh_cave.schem or a schematic path relative to the game directory or absolute.")
    @Config.DefaultString("normal_cave.schem")
    public static String scenePath = "normal_cave.schem";

    @Config.Comment("Show running machines and hot coils where enabled in the schematic.")
    @Config.DefaultBoolean(true)
    public static boolean activeMachines = true;
}
