package com.touchboom.shell;

import com.cnhub.api.CnHubApi;
import net.minecraft.class_310;
import net.minecraft.server.MinecraftServer;
import org.lwjgl.glfw.GLFW;

final class BoomHubRealBridge {
    private BoomHubRealBridge() {}

    static boolean isEnabled(String modId) { return CnHubApi.isEnabled(modId); }

    static void setEnabled(String modId, boolean enabled, MinecraftServer server, boolean broadcast) {
        CnHubApi.setEnabled(modId, enabled, server, broadcast);
    }

    static void registerMain() {
        CnHubApi.registerMod(new CnHubApi.ModDescriptor(
                BoomBridge.MOD_ID,
                "碰啥炸啥挑战",
                "左/右键与禁抬头/禁低头即爆",
                CnHubApi.ModCategory.GAMEPLAY,
                40,
                false,
                (enabled, server) -> {
                    if (!enabled && BoomBridge.getEngine() != null && server != null) {
                        BoomBridge.getEngine().forceCleanupOnDisable(server);
                    }
                }
        ));
    }

    static void registerClient() {
        CnHubApi.bindClientKey(BoomBridge.MOD_ID, "打开爆炸规则配置台", GLFW.GLFW_KEY_O, () -> BoomBridge.KEY_CONFIG);
        CnHubApi.setClientMenuOpener(BoomBridge.MOD_ID, () -> {
            class_310 mc = class_310.method_1551();
            BoomHotEngine e = BoomBridge.getEngine();
            if (mc != null && e != null) {
                mc.method_1507(e.createConfigScreen(mc.field_1755));
            }
        });
    }
}
