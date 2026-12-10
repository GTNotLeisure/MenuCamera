package dev.menucamera.config;

import com.gtnewhorizon.gtnhlib.config.Config;

import dev.menucamera.MenuCamera;

@Config(modid = MenuCamera.MOD_ID)
@Config.LangKeyPattern(pattern = "menu_camera.config.%cat.%field", fullyQualified = true)
public class MenuConfig {

    @Config.Comment("Use the animated Menu Camera main menu when CustomMainMenu is installed.")
    @Config.DefaultBoolean(true)
    public static boolean overrideCustomMainMenu = true;
}
