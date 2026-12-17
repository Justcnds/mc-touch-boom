package com.touchboom.shell;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;

public final class BoomHubCompat {
    private static final boolean HUB_LOADED = FabricLoader.getInstance().isModLoaded("cnhub");
    private static volatile boolean standaloneEnabled = true;

    private BoomHubCompat() {}

    public static boolean isHubLoaded() { return HUB_LOADED; }

    public static boolean isEnabled(String modId) {
        return HUB_LOADED ? BoomHubRealBridge.isEnabled(modId) : standaloneEnabled;
    }

    public static void setEnabled(String modId, boolean enabled, MinecraftServer server, boolean broadcast) {
        standaloneEnabled = enabled;
        if (HUB_LOADED) {
            BoomHubRealBridge.setEnabled(modId, enabled, server, broadcast);
        } else if (!enabled && BoomBridge.getEngine() != null && server != null) {
            BoomBridge.getEngine().forceCleanupOnDisable(server);
        }
    }

    public static void registerMain() {
        if (HUB_LOADED) BoomHubRealBridge.registerMain();
    }

    public static void registerClient() {
        if (HUB_LOADED) BoomHubRealBridge.registerClient();
    }
}
