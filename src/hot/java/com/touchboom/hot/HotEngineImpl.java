package com.touchboom.hot;

import com.touchboom.shell.BoomHubCompat;
import com.mojang.brigadier.context.CommandContext;
import com.touchboom.shell.BoomBridge;
import com.touchboom.shell.BoomHotEngine;
import net.minecraft.class_2168;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.class_437;
import net.minecraft.server.MinecraftServer;

import java.util.Locale;

public class HotEngineImpl implements BoomHotEngine {
    private boolean lastInMenu = false;

    @Override
    public void onInit() {
        BoomConfig.get();
        try {
            class_310 mc = class_310.method_1551();
            if (mc != null) mc.execute(PixelUiHelper::reloadTexturesFromDisk);
        } catch (Throwable ignored) {}
    }

    @Override
    public void shutdown() {}

    @Override
    public void onServerTick(MinecraftServer server) {
        BoomRuleEngine.get().tick(server);
    }

    @Override
    public void onPlayerJoin(class_3222 player) {
        BoomBridge.sendConfigToClient(player, BoomConfig.get().toJson());
    }

    @Override
    public void onLeftClickServer(class_3222 player) {
        BoomRuleEngine.get().handleLeftClick(player);
    }

    @Override
    public void onRightClickServer(class_3222 player) {
        BoomRuleEngine.get().handleRightClick(player);
    }

    @Override
    public void onPlayerHurt(class_3222 player) {
        BoomRuleEngine.get().handleHurt(player);
    }

    @Override
    public void onReceiveClientPacket(class_3222 player, String type, String payload) {
        if (player == null || type == null) return;
        switch (type) {
            case "left_click" -> BoomRuleEngine.get().handleLeftClick(player);
            case "right_click" -> BoomRuleEngine.get().handleRightClick(player);
            case "camera_photo" -> BoomRuleEngine.get().handleCameraPhotoShot(player, payload);
            case "menu_state" -> BoomRuleEngine.get().setClientMenuOpen(player.method_5667(), "1".equals(payload));
            case "sync_cfg" -> {
                if (player.method_5687(2) || player.method_5682().method_3760().method_14571().size() <= 1) {
                    boolean prevEnabled = BoomConfig.get().enabled;
                    BoomConfig.get().applyJson(payload);
                    boolean nowEnabled = BoomConfig.get().enabled;
                    if (nowEnabled != prevEnabled || (!nowEnabled && BoomHubCompat.isEnabled(BoomBridge.MOD_ID))) {
                        BoomHubCompat.setEnabled(BoomBridge.MOD_ID, nowEnabled, player.method_5682(), true);
                    }
                    String json = BoomConfig.get().toJson();
                    for (class_3222 sp : player.method_5682().method_3760().method_14571()) {
                        BoomBridge.sendConfigToClient(sp, json);
                    }
                }
            }
            case "master_enable" -> {
                if (player.method_5687(2) || player.method_5682().method_3760().method_14571().size() <= 1) {
                    boolean want = "1".equals(payload);
                    BoomConfig.get().enabled = want;
                    BoomConfig.get().save();
                    BoomHubCompat.setEnabled(BoomBridge.MOD_ID, want, player.method_5682(), true);
                    broadcastCfg(player.method_5682());
                }
            }
        }
    }

    @Override
    public int onCommand(CommandContext<class_2168> ctx, String rawArgs) {
        if (ctx == null) return 0;
        String[] parts = rawArgs == null ? new String[0] : rawArgs.trim().split("\\s+");
        String sub = parts.length > 0 ? parts[0].toLowerCase(Locale.ROOT) : "";
        BoomConfig cfg = BoomConfig.get();

        switch (sub) {
            case "", "help" -> ctx.getSource().method_9226(() -> class_2561.method_43470(
                    "§c[碰啥炸啥] §f可用指令: §e/boom toggle §7| §e/boom nolookup §7| §e/boom nolookdown §7| §e/boom reload\n" +
                            "§7也可随时按 §e[" + BoomBridge.getConfigKeyLabel() + "] §7打开后台图形配置台"
            ), false);
            case "toggle" -> {
                boolean want = !(cfg.enabled && BoomHubCompat.isEnabled(BoomBridge.MOD_ID));
                cfg.enabled = want;
                cfg.save();
                BoomHubCompat.setEnabled(BoomBridge.MOD_ID, want, ctx.getSource().method_9211(), true);
                broadcastCfg(ctx.getSource().method_9211());
                ctx.getSource().method_9226(() -> class_2561.method_43470("§c[碰啥炸啥] 总开关: " + (want ? "§a已开启" : "§7已关闭")), false);
            }
            case "nolookup" -> {
                cfg.ruleNoLookUp = !cfg.ruleNoLookUp;
                cfg.save();
                broadcastCfg(ctx.getSource().method_9211());
                ctx.getSource().method_9226(() -> class_2561.method_43470("§c[碰啥炸啥] 禁止向上看: " + (cfg.ruleNoLookUp ? "§a已开启" : "§7已关闭")), false);
            }
            case "nolookdown" -> {
                cfg.ruleNoLookDown = !cfg.ruleNoLookDown;
                cfg.save();
                broadcastCfg(ctx.getSource().method_9211());
                ctx.getSource().method_9226(() -> class_2561.method_43470("§c[碰啥炸啥] 禁止向下看: " + (cfg.ruleNoLookDown ? "§a已开启" : "§7已关闭")), false);
            }
            case "left" -> {
                cfg.ruleLeftClick = !cfg.ruleLeftClick;
                cfg.save();
                broadcastCfg(ctx.getSource().method_9211());
            }
            case "right" -> {
                cfg.ruleRightClick = !cfg.ruleRightClick;
                cfg.save();
                broadcastCfg(ctx.getSource().method_9211());
            }
            case "photo" -> {
                cfg.ruleCameraPhotoBoom = !cfg.ruleCameraPhotoBoom;
                cfg.save();
                broadcastCfg(ctx.getSource().method_9211());
                ctx.getSource().method_9226(() -> class_2561.method_43470("§c[碰啥炸啥] 拍照实体爆炸: " + (cfg.ruleCameraPhotoBoom ? "§a已开启" : "§7已关闭")), false);
            }
            default -> ctx.getSource().method_9213(class_2561.method_43470("§c未知子命令: " + sub));
        }
        return 1;
    }

    private void broadcastCfg(MinecraftServer server) {
        if (server == null) return;
        String json = BoomConfig.get().toJson();
        for (class_3222 sp : server.method_3760().method_14571()) {
            BoomBridge.sendConfigToClient(sp, json);
        }
    }

    @Override
    public void onClientTick() {
        class_310 client = class_310.method_1551();
        if (client == null || client.field_1724 == null) return;

        boolean inMenuNow = isExemptOwnMenu(client.field_1755);
        if (inMenuNow != lastInMenu) {
            lastInMenu = inMenuNow;
            BoomBridge.sendToServer("menu_state", inMenuNow ? "1" : "0");
        }

        while (BoomBridge.KEY_CONFIG != null && BoomBridge.KEY_CONFIG.method_1436()) {
            if (client.field_1755 == null) {
                client.method_1507(new BoomConfigScreen(null));
            }
        }
    }

    private static boolean isExemptOwnMenu(class_437 screen) {
        if (screen == null) return false;
        String cls = screen.getClass().getName();
        return cls.startsWith("com.touchboom.") || cls.startsWith("com.cnhub.");
    }

    @Override
    public void onClientReceiveConfig(String json) {
        BoomConfig.get().applyJson(json);
    }

    @Override
    public void onClientReload() {
        PixelUiHelper.reloadTexturesFromDisk();
        class_310 mc = class_310.method_1551();
        if (mc != null && mc.field_1755 instanceof BoomConfigScreen) {
            mc.method_1507(new BoomConfigScreen(null));
        } else if (mc != null && mc.field_1755 instanceof BoomAdvancedScreen) {
            mc.method_1507(new BoomAdvancedScreen(new BoomConfigScreen(null)));
        }
    }

    @Override
    public class_437 createConfigScreen(class_437 parent) {
        return new BoomConfigScreen(parent);
    }

    @Override
    public void forceCleanupOnDisable(MinecraftServer server) {
        BoomRuleEngine.get().clearState();
        BoomConfig cfg = BoomConfig.get();
        if (cfg.enabled) {
            cfg.enabled = false;
            cfg.save();
            broadcastCfg(server);
        }
    }
}
