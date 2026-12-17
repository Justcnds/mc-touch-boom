package com.touchboom.shell;

import com.touchboom.shell.BoomHubCompat;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_1269;
import net.minecraft.class_1271;
import net.minecraft.class_1799;
import net.minecraft.class_2168;
import net.minecraft.class_2170;
import net.minecraft.class_2561;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.class_3675;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Static Fabric Shell for touchboom ("碰啥炸啥挑战").
 */
public class BoomShellMod implements ModInitializer, ClientModInitializer {
    private static boolean mainInit = false;
    private static boolean clientInit = false;
    private static int autoWatchTicks = 0;
    private static long lastKnownHotMtime = 0L;

    @Override
    public void onInitialize() {
        if (mainInit) return;
        mainInit = true;

        BoomHubCompat.registerMain();

        CommandRegistrationCallback.EVENT.register((dispatcher, reg, env) -> {
            registerRoot(dispatcher, "boom");
            registerRoot(dispatcher, "tb");
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> {
            BoomHotEngine e = BoomBridge.getEngine();
            if (e != null) e.onPlayerJoin(handler.field_14140);
        }));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            checkAutoHotReload(server);
            if (!BoomHubCompat.isEnabled(BoomBridge.MOD_ID)) return;
            BoomHotEngine e = BoomBridge.getEngine();
            if (e != null) e.onServerTick(server);
        });

        AttackBlockCallback.EVENT.register((player, world, hand, pos, dir) -> {
            if (!BoomHubCompat.isEnabled(BoomBridge.MOD_ID)) return class_1269.field_5811;
            if (!world.field_9236 && player instanceof class_3222 sp && BoomBridge.getEngine() != null) {
                BoomBridge.getEngine().onLeftClickServer(sp);
            }
            return class_1269.field_5811;
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!BoomHubCompat.isEnabled(BoomBridge.MOD_ID)) return class_1269.field_5811;
            if (!world.field_9236 && player instanceof class_3222 sp && BoomBridge.getEngine() != null) {
                BoomBridge.getEngine().onLeftClickServer(sp);
            }
            return class_1269.field_5811;
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (!BoomHubCompat.isEnabled(BoomBridge.MOD_ID)) return class_1269.field_5811;
            if (!world.field_9236 && player instanceof class_3222 sp && BoomBridge.getEngine() != null) {
                BoomBridge.getEngine().onRightClickServer(sp);
            }
            return class_1269.field_5811;
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            class_1799 stack = player.method_5998(hand);
            if (!BoomHubCompat.isEnabled(BoomBridge.MOD_ID)) return class_1271.method_22430(stack);
            if (!world.field_9236 && player instanceof class_3222 sp && BoomBridge.getEngine() != null) {
                BoomBridge.getEngine().onRightClickServer(sp);
            }
            return class_1271.method_22430(stack);
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!BoomHubCompat.isEnabled(BoomBridge.MOD_ID)) return true;
            if (entity instanceof class_3222 sp && BoomBridge.getEngine() != null) {
                BoomBridge.getEngine().onPlayerHurt(sp);
            }
            return true;
        });

        ServerPlayNetworking.registerGlobalReceiver(BoomBridge.C2S_ACTION, (server, player, handler, buf, sender) -> {
            String type = buf.method_19772();
            String payload = buf.method_19772();
            server.execute(() -> {
                BoomHotEngine e = BoomBridge.getEngine();
                if (e != null) e.onReceiveClientPacket(player, type, payload);
            });
        });

        ensureHotEngineLoaded("shell-main-init");
    }

    @Override
    public void onInitializeClient() {
        if (clientInit) return;
        clientInit = true;

        BoomBridge.KEY_CONFIG = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.touchboom.config", class_3675.class_307.field_1668, GLFW.GLFW_KEY_O, "category.touchboom"));

        BoomHubCompat.registerClient();

        ClientPlayNetworking.registerGlobalReceiver(BoomBridge.S2C_CFG, (client, handler, buf, sender) -> {
            String json = buf.method_19772();
            client.execute(() -> {
                BoomHotEngine e = BoomBridge.getEngine();
                if (e != null) e.onClientReceiveConfig(json);
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(BoomBridge.S2C_RELOAD, (client, handler, buf, sender) ->
                client.execute(() -> {
                    String path = resolveHotJarPath();
                    if (path != null) BoomBridge.loadHotJar(path, "s2c:/boom reload");
                    BoomHotEngine e = BoomBridge.getEngine();
                    if (e != null) e.onClientReload();
                }));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.field_1724 == null) return;
            BoomHotEngine e = BoomBridge.getEngine();
            if (e != null) e.onClientTick();
        });

        ensureHotEngineLoaded("shell-client-init");
    }

    private static void registerRoot(CommandDispatcher<class_2168> dispatcher, String name) {
        dispatcher.register(class_2170.method_9247(name)
                .executes(ctx -> forwardCmd(ctx, ""))
                .then(class_2170.method_9247("reload").executes(BoomShellMod::reloadHotCommand))
                .then(class_2170.method_9244("args", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            String raw = StringArgumentType.getString(ctx, "args");
                            if ("reload".equalsIgnoreCase(raw.trim())) {
                                return reloadHotCommand(ctx);
                            }
                            return forwardCmd(ctx, raw);
                        })));
    }

    private static int forwardCmd(CommandContext<class_2168> ctx, String raw) {
        BoomHotEngine e = BoomBridge.getEngine();
        if (e == null) {
            ctx.getSource().method_9213(class_2561.method_43470("§c[TouchBoom] Hot engine not loaded!"));
            return 0;
        }
        return e.onCommand(ctx, raw);
    }

    private static void checkAutoHotReload(net.minecraft.server.MinecraftServer server) {
        if (++autoWatchTicks % 20 != 0) return;
        File devHot = new File("E:\\cursorProject\\mc-touch-boom\\build\\libs\\mc-touch-boom-hot.jar");
        if (!devHot.isFile()) return;
        long mtime = devHot.lastModified();
        if (lastKnownHotMtime == 0L) {
            lastKnownHotMtime = mtime;
            return;
        }
        if (mtime > lastKnownHotMtime + 500L) {
            lastKnownHotMtime = mtime;
            if (BoomBridge.loadHotJar(devHot.getAbsolutePath(), "auto-watch") && server != null && server.method_3760() != null) {
                for (class_3222 p : server.method_3760().method_14571()) {
                    BoomBridge.sendReloadSignal(p);
                    BoomHotEngine e = BoomBridge.getEngine();
                    if (e != null) e.onPlayerJoin(p);
                }
            }
        }
    }

    private static int reloadHotCommand(CommandContext<class_2168> ctx) {
        String path = resolveHotJarPath();
        if (path == null) {
            ctx.getSource().method_9213(class_2561.method_43470("§c[TouchBoom] 找不到热加载 JAR"));
            return 0;
        }
        if (BoomBridge.loadHotJar(path, "command:/boom reload")) {
            for (class_3222 p : ctx.getSource().method_9211().method_3760().method_14571()) {
                BoomBridge.sendReloadSignal(p);
                BoomHotEngine e = BoomBridge.getEngine();
                if (e != null) e.onPlayerJoin(p);
            }
            ctx.getSource().method_9226(() -> class_2561.method_43470("§a[碰啥炸啥] 热加载成功！(无需重启游戏)"), false);
            return 1;
        }
        return 0;
    }

    private static synchronized void ensureHotEngineLoaded(String reason) {
        if (BoomBridge.getEngine() != null) return;
        String path = resolveHotJarPath();
        if (path != null) BoomBridge.loadHotJar(path, reason);
    }

    private static String resolveHotJarPath() {
        String existing = BoomBridge.getLastHotJarPath();
        if (existing != null && new File(existing).isFile()) return existing;
        String devPath = "E:\\cursorProject\\mc-touch-boom\\build\\libs\\mc-touch-boom-hot.jar";
        if (new File(devPath).isFile()) return devPath;
        Path cfgJar = FabricLoader.getInstance().getConfigDir().resolve("mc-touch-boom").resolve("hot.jar");
        try {
            if (!Files.isRegularFile(cfgJar)) {
                try (InputStream in = BoomShellMod.class.getResourceAsStream("/hot-bundle/mc-touch-boom-hot.jar")) {
                    if (in != null) {
                        Files.createDirectories(cfgJar.getParent());
                        Files.copy(in, cfgJar, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        } catch (Throwable ignored) {}
        return cfgJar.toFile().isFile() ? cfgJar.toAbsolutePath().toString() : null;
    }
}
