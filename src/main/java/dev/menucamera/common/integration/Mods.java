package dev.menucamera.common.integration;

import org.jetbrains.annotations.NotNull;

import com.gtnewhorizon.gtnhlib.util.data.IMod;
import com.gtnewhorizon.gtnhmixins.builders.ITargetMod;
import com.gtnewhorizon.gtnhmixins.builders.TargetModBuilder;

import cpw.mods.fml.common.Loader;

public enum Mods implements IMod, ITargetMod {

    CustomMainMenu("custommainmenu"),
    Angelica("angelica"),
    EtFuturum("etfuturum"),
    Credits("gtnhcredits");

    private final String modid;
    private final TargetModBuilder targetBuilder;

    Mods(String modid) {
        this.modid = modid;
        this.targetBuilder = new TargetModBuilder().setModId(modid);
    }

    @NotNull
    @Override
    public TargetModBuilder getBuilder() {
        return targetBuilder;
    }

    @Override
    public boolean isModLoaded() {
        return Loader.isModLoaded(modid);
    }

    @Override
    public String getID() {
        return modid;
    }

    @Override
    public String getResourceLocation() {
        return modid;
    }
}
