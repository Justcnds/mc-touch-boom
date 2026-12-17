package com.touchboom.hot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class BoomConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("mc-touch-boom").resolve("config.json");

    public boolean enabled = true;
    public boolean ruleLeftClick = true;
    public boolean ruleRightClick = true;
    public boolean ruleNoLookUp = false;
    public boolean ruleNoLookDown = false;
    public float pitchToleranceDeg = 1.0f;

    public boolean ruleJump = false;
    public boolean ruleMove = false;
    public boolean ruleSneak = false;
    public boolean ruleDrop = false;
    public boolean ruleHurt = false;
    public boolean ruleCameraPhotoBoom = false;

    public float explosionPower = 4.0f;
    public boolean breakBlocks = true;
    public boolean lethalBoost = true;
    public boolean protectCreative = true;
    public int cooldownTicks = 15;

    private static BoomConfig INSTANCE;

    public static synchronized BoomConfig get() {
        if (INSTANCE == null) {
            INSTANCE = load();
        }
        return INSTANCE;
    }

    public static synchronized BoomConfig load() {
        try {
            if (Files.isRegularFile(FILE)) {
                String json = Files.readString(FILE, StandardCharsets.UTF_8);
                BoomConfig loaded = GSON.fromJson(json, BoomConfig.class);
                if (loaded != null) {
                    loaded.clamp();
                    return loaded;
                }
            }
        } catch (Throwable t) {
            t.printStackTrace(System.err);
        }
        BoomConfig def = new BoomConfig();
        def.save();
        return def;
    }

    public synchronized void save() {
        clamp();
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            t.printStackTrace(System.err);
        }
    }

    public synchronized String toJson() {
        clamp();
        return GSON.toJson(this);
    }

    public synchronized void applyJson(String json) {
        if (json == null || json.isBlank()) return;
        try {
            BoomConfig parsed = GSON.fromJson(json, BoomConfig.class);
            if (parsed == null) return;
            this.enabled = parsed.enabled;
            this.ruleLeftClick = parsed.ruleLeftClick;
            this.ruleRightClick = parsed.ruleRightClick;
            this.ruleNoLookUp = parsed.ruleNoLookUp;
            this.ruleNoLookDown = parsed.ruleNoLookDown;
            this.pitchToleranceDeg = parsed.pitchToleranceDeg;
            this.ruleJump = parsed.ruleJump;
            this.ruleMove = parsed.ruleMove;
            this.ruleSneak = parsed.ruleSneak;
            this.ruleDrop = parsed.ruleDrop;
            this.ruleHurt = parsed.ruleHurt;
            this.ruleCameraPhotoBoom = parsed.ruleCameraPhotoBoom;
            this.explosionPower = parsed.explosionPower;
            this.breakBlocks = parsed.breakBlocks;
            this.lethalBoost = parsed.lethalBoost;
            this.protectCreative = parsed.protectCreative;
            this.cooldownTicks = parsed.cooldownTicks;
            save();
        } catch (Throwable ignored) {}
    }

    public void clamp() {
        pitchToleranceDeg = Math.max(0.0f, Math.min(45.0f, pitchToleranceDeg));
        explosionPower = Math.max(0.0f, Math.min(100.0f, explosionPower));
        cooldownTicks = Math.max(0, Math.min(1200, cooldownTicks));
    }

    public synchronized void resetDefaults() {
        enabled = true;
        ruleLeftClick = true;
        ruleRightClick = true;
        ruleNoLookUp = false;
        ruleNoLookDown = false;
        pitchToleranceDeg = 1.0f;
        ruleJump = false;
        ruleMove = false;
        ruleSneak = false;
        ruleDrop = false;
        ruleHurt = false;
        ruleCameraPhotoBoom = false;
        explosionPower = 4.0f;
        breakBlocks = true;
        lethalBoost = true;
        protectCreative = true;
        cooldownTicks = 15;
        save();
    }
}
