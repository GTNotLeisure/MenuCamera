package dev.menucamera.client;

import com.gtnewhorizon.gtnhlib.config.ConfigException;
import com.gtnewhorizon.gtnhlib.config.ConfigurationManager;

import dev.menucamera.CommonProxy;
import dev.menucamera.config.MenuConfig;

public final class ClientProxy extends CommonProxy {

    @Override
    public void preInit() {
        try {
            ConfigurationManager.registerConfig(MenuConfig.class);
        } catch (ConfigException e) {
            throw new IllegalStateException("Could not load the Menu Camera configuration", e);
        }
        ClientHooks.register();
    }
}
