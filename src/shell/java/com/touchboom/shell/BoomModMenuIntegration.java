package com.touchboom.shell;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public class BoomModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            BoomHotEngine engine = BoomBridge.getEngine();
            return engine != null ? engine.createConfigScreen(parent) : parent;
        };
    }
}
