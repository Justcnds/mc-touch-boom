package com.touchboom.shell;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.class_1657;
import net.minecraft.class_2168;
import net.minecraft.class_3222;
import net.minecraft.class_437;
import net.minecraft.server.MinecraftServer;

public interface BoomHotEngine {
    void onInit();
    void shutdown();

    void onServerTick(MinecraftServer server);
    void onPlayerJoin(class_3222 player);
    void onLeftClickServer(class_3222 player);
    void onRightClickServer(class_3222 player);
    void onPlayerHurt(class_3222 player);
    void onReceiveClientPacket(class_3222 player, String type, String payload);
    int onCommand(CommandContext<class_2168> ctx, String rawArgs);

    void onClientTick();
    void onClientReceiveConfig(String json);
    void onClientReload();
    class_437 createConfigScreen(class_437 parent);
    void forceCleanupOnDisable(MinecraftServer server);
}
