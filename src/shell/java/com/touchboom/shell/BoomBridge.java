package com.touchboom.shell;

import com.touchboom.shell.BoomHubCompat;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.class_2540;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_3222;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Static KnotClassLoader bridge & child-first hot loader for touchboom.
 */
public final class BoomBridge {
    public static final String MOD_ID = "touchboom";
    public static final class_2960 C2S_ACTION = new class_2960(MOD_ID, "c2s_action");
    public static final class_2960 S2C_CFG = new class_2960(MOD_ID, "s2c_cfg");
    public static final class_2960 S2C_RELOAD = new class_2960(MOD_ID, "s2c_reload");

    public static class_304 KEY_CONFIG;

    private static volatile BoomHotEngine ENGINE;
    private static volatile ChildFirstHotLoader ACTIVE_LOADER;
    private static volatile String LAST_HOT_JAR_PATH;
    private static volatile long lastLeftClickMs = 0L;
    private static volatile long lastRightClickMs = 0L;
    private static volatile long lastExemptClickMs = 0L;

    private BoomBridge() {}

    public static boolean isExemptOwnMenu(net.minecraft.class_437 screen) {
        if (screen == null) return false;
        String cls = screen.getClass().getName();
        return cls.startsWith("com.touchboom.") || cls.startsWith("com.cnhub.");
    }

    public static void markExemptMenuClickNow() {
        lastExemptClickMs = System.currentTimeMillis();
    }

    public static BoomHotEngine getEngine() {
        return ENGINE;
    }

    public static String getLastHotJarPath() {
        return LAST_HOT_JAR_PATH;
    }

    /**
     * Always reads the live user-configured localized key text from Minecraft's Options.
     */
    public static String getConfigKeyLabel() {
        if (KEY_CONFIG == null) return "O";
        try {
            return KEY_CONFIG.method_16007().getString();
        } catch (Throwable ignored) {
            return "O";
        }
    }

    public static void onClientLeftClickAttack() {
        if (!BoomHubCompat.isEnabled(MOD_ID)) return;
        long now = System.currentTimeMillis();
        if (now - lastExemptClickMs < 200L) return;
        if (now - lastLeftClickMs < 35L) return;
        lastLeftClickMs = now;
        sendToServer("left_click", "");
    }

    public static void onClientRightClickUse() {
        if (!BoomHubCompat.isEnabled(MOD_ID)) return;
        long now = System.currentTimeMillis();
        if (now - lastExemptClickMs < 200L) return;
        if (now - lastRightClickMs < 35L) return;
        lastRightClickMs = now;
        sendToServer("right_click", "");
    }

    public static void sendToServer(String type, String payload) {
        if (!ClientPlayNetworking.canSend(C2S_ACTION)) return;
        class_2540 buf = PacketByteBufs.create();
        buf.method_10814(type);
        buf.method_10814(payload != null ? payload : "");
        ClientPlayNetworking.send(C2S_ACTION, buf);
    }

    public static void sendConfigToClient(class_3222 player, String json) {
        if (player == null || json == null) return;
        class_2540 buf = PacketByteBufs.create();
        buf.method_10814(json);
        ServerPlayNetworking.send(player, S2C_CFG, buf);
    }

    public static void sendReloadSignal(class_3222 player) {
        if (player == null) return;
        ServerPlayNetworking.send(player, S2C_RELOAD, PacketByteBufs.create());
    }

    public static synchronized boolean loadHotJar(String jarPath, String reason) {
        if (jarPath == null || jarPath.isBlank()) return false;
        File src = new File(jarPath);
        if (!src.isFile()) return false;
        try {
            Path tempDir = Path.of(System.getProperty("java.io.tmpdir"), "touchboom-hot-cache");
            Files.createDirectories(tempDir);
            Path tempJar = tempDir.resolve("hot-" + System.currentTimeMillis() + ".jar");
            Files.copy(src.toPath(), tempJar, StandardCopyOption.REPLACE_EXISTING);

            BoomHotEngine prev = ENGINE;
            ChildFirstHotLoader prevLoader = ACTIVE_LOADER;

            ChildFirstHotLoader nextLoader = new ChildFirstHotLoader(new URL[]{tempJar.toUri().toURL()}, BoomBridge.class.getClassLoader());
            Class<?> implClass = Class.forName("com.touchboom.hot.HotEngineImpl", true, nextLoader);
            BoomHotEngine nextEngine = (BoomHotEngine) implClass.getDeclaredConstructor().newInstance();

            if (prev != null) {
                try { prev.shutdown(); } catch (Throwable t) { t.printStackTrace(System.err); }
            }
            ENGINE = nextEngine;
            ACTIVE_LOADER = nextLoader;
            LAST_HOT_JAR_PATH = src.getAbsolutePath();
            nextEngine.onInit();

            if (prevLoader != null) {
                try { prevLoader.close(); } catch (Throwable ignored) {}
            }
            System.out.println("[TouchBoom] Loaded hot JAR (" + reason + ") from " + src.getAbsolutePath());
            return true;
        } catch (Throwable t) {
            System.err.println("[TouchBoom] Failed loading hot JAR (" + reason + "): " + t);
            t.printStackTrace(System.err);
            return false;
        }
    }

    public static final class ChildFirstHotLoader extends URLClassLoader {
        private final ClassLoader platformLoader = ClassLoader.getPlatformClassLoader();
        private final ClassLoader systemLoader = ClassLoader.getSystemClassLoader();

        ChildFirstHotLoader(URL[] urls, ClassLoader parent) {
            super("TouchBoomHotLoader", urls, parent);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c != null) {
                    if (resolve) resolveClass(c);
                    return c;
                }
                if (name.startsWith("com.touchboom.hot.")) {
                    try {
                        c = findClass(name);
                        if (resolve) resolveClass(c);
                        return c;
                    } catch (ClassNotFoundException ignored) {}
                }
                ClassLoader parent = getParent();
                if (parent != null) {
                    try {
                        c = parent.loadClass(name);
                        if (resolve) resolveClass(c);
                        return c;
                    } catch (ClassNotFoundException ignored) {}
                }
                try {
                    c = findClass(name);
                    if (resolve) resolveClass(c);
                    return c;
                } catch (ClassNotFoundException ignored) {}
                try {
                    c = platformLoader.loadClass(name);
                    if (resolve) resolveClass(c);
                    return c;
                } catch (ClassNotFoundException ignored) {}
                c = systemLoader.loadClass(name);
                if (resolve) resolveClass(c);
                return c;
            }
        }
    }
}
