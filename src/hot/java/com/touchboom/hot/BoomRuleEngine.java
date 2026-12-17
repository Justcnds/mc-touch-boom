package com.touchboom.hot;

import com.touchboom.shell.BoomHubCompat;
import com.touchboom.shell.BoomBridge;
import net.minecraft.class_1282;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1542;
import net.minecraft.class_1927;
import net.minecraft.class_1937;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_3959;
import net.minecraft.class_3965;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Evaluates clean, zero-HUD explosion triggers on ServerPlayers.
 * Supports independent No-Look-Up / No-Look-Down horizon limits, left/right clicks,
 * and optional movement/jump/sneak/drop/hurt rules.
 */
public final class BoomRuleEngine {
    private static final BoomRuleEngine INSTANCE = new BoomRuleEngine();

    public static BoomRuleEngine get() {
        return INSTANCE;
    }

    private static final class Track {
        double lastX, lastY, lastZ;
        boolean hasPos = false;
        boolean wasSneaking = false;
        boolean wasOnGround = true;
        boolean wasDead = false;
        long cooldownUntilTick = 0L;
        long cooldownUntilMs = 0L;
        long lastClickBlastMs = 0L;
        long graceUntilTick = 0L;
        boolean inMenu = false;
        int lastDropScanItems = 0;
    }

    private final Map<UUID, Track> tracks = new HashMap<>();
    private long serverTicks = 0L;

    private BoomRuleEngine() {}

    public synchronized void clearState() {
        tracks.clear();
    }

    public synchronized void setClientMenuOpen(UUID uuid, boolean open) {
        Track t = tracks.computeIfAbsent(uuid, k -> new Track());
        boolean wasOpen = t.inMenu;
        t.inMenu = open;
        if (wasOpen && !open) {
            // Brief 10-tick grace when exiting menu so mouse settling doesn't insta-trigger
            t.graceUntilTick = serverTicks + 10L;
        }
    }

    public synchronized void tick(MinecraftServer server) {
        serverTicks++;
        if (server == null || !BoomHubCompat.isEnabled(BoomBridge.MOD_ID)) return;
        BoomConfig cfg = BoomConfig.get();
        if (!cfg.enabled) {
            // F9 hub enabled this mod -> mirror into BoomConfig.enabled and sync to clients
            cfg.enabled = true;
            cfg.save();
            String json = cfg.toJson();
            for (class_3222 p : server.method_3760().method_14571()) {
                BoomBridge.sendConfigToClient(p, json);
            }
        }

        for (class_3222 sp : server.method_3760().method_14571()) {
            evaluatePlayer(sp, cfg);
        }
    }

    private void evaluatePlayer(class_3222 sp, BoomConfig cfg) {
        if (sp == null) return;
        Track t = tracks.computeIfAbsent(sp.method_5667(), k -> new Track());

        boolean deadNow = sp.method_29504();
        if (deadNow) {
            t.wasDead = true;
            t.hasPos = false;
            return;
        }
        if (t.wasDead) {
            t.wasDead = false;
            t.hasPos = false;
            t.graceUntilTick = serverTicks + 20L;
        }

        if (isExempt(sp, cfg) || t.inMenu || serverTicks < t.graceUntilTick) {
            updateBaseline(sp, t);
            return;
        }

        // 1. Independent Pitch Rules ("不能向上看" & "不能向下看")
        float pitch = sp.method_36455(); // negative = looking UP, positive = looking DOWN
        if (cfg.ruleNoLookUp && pitch < -cfg.pitchToleranceDeg) {
            if (tryExplode(sp, cfg)) { updateBaseline(sp, t); return; }
        }
        if (cfg.ruleNoLookDown && pitch > cfg.pitchToleranceDeg) {
            if (tryExplode(sp, cfg)) { updateBaseline(sp, t); return; }
        }

        // 2. Sneak toggle
        boolean sneakNow = sp.method_5715();
        if (cfg.ruleSneak && sneakNow && !t.wasSneaking) {
            if (tryExplode(sp, cfg)) { updateBaseline(sp, t); return; }
        }

        // 3. Jump detection (left ground with upward velocity)
        boolean onGround = sp.method_24828();
        if (cfg.ruleJump && t.wasOnGround && !onGround && sp.method_18798().field_1351 > 0.15) {
            if (tryExplode(sp, cfg)) { updateBaseline(sp, t); return; }
        }

        // 4. Horizontal Move detection
        if (cfg.ruleMove && t.hasPos) {
            double dx = sp.method_23317() - t.lastX;
            double dz = sp.method_23321() - t.lastZ;
            if (dx * dx + dz * dz > 0.0025) {
                if (tryExplode(sp, cfg)) { updateBaseline(sp, t); return; }
            }
        }

        // 5. Drop item detection (fresh player-thrown ItemEntity right in front)
        if (cfg.ruleDrop && serverTicks % 2 == 0) {
            class_3218 world = sp.method_51469();
            class_238 box = sp.method_5829().method_1014(2.5);
            int thrownByMe = 0;
            for (class_1542 itemEnt : world.method_18467(class_1542.class, box)) {
                if (itemEnt.field_6012 < 6 && sp.method_5667().equals(itemEnt.method_6985())) {
                    thrownByMe++;
                }
            }
            if (thrownByMe > t.lastDropScanItems) {
                t.lastDropScanItems = thrownByMe;
                tryExplode(sp, cfg);
            } else {
                t.lastDropScanItems = thrownByMe;
            }
        }

        updateBaseline(sp, t);
    }

    private void updateBaseline(class_3222 sp, Track t) {
        t.lastX = sp.method_23317();
        t.lastY = sp.method_23318();
        t.lastZ = sp.method_23321();
        t.hasPos = true;
        t.wasSneaking = sp.method_5715();
        t.wasOnGround = sp.method_24828();
    }

    public synchronized void handleLeftClick(class_3222 sp) {
        BoomConfig cfg = BoomConfig.get();
        if (!cfg.enabled || !cfg.ruleLeftClick || isExempt(sp, cfg)) return;
        tryExplode(sp, cfg, true);
    }

    public synchronized void handleRightClick(class_3222 sp) {
        BoomConfig cfg = BoomConfig.get();
        if (!cfg.enabled || !cfg.ruleRightClick || isExempt(sp, cfg)) return;
        tryExplode(sp, cfg, true);
    }

    public synchronized void handleHurt(class_3222 sp) {
        BoomConfig cfg = BoomConfig.get();
        if (!cfg.enabled || !cfg.ruleHurt || isExempt(sp, cfg)) return;
        tryExplode(sp, cfg, false);
    }

    /**
     * Cross-mod entertainment hook for mc-cn-camera:
     * When enabled, ANY visible entity captured inside the camera's photo frustum
     * (mobs, animals, villagers, items, armor stands, AND players including the photographer in selfie/tripod shots!)
     * immediately explodes!
     */
    public synchronized void handleCameraPhotoShot(class_3222 photographer, String payload) {
        if (photographer == null || payload == null || payload.isBlank()) return;
        if (!BoomHubCompat.isEnabled(BoomBridge.MOD_ID)) return;
        BoomConfig cfg = BoomConfig.get();
        if (!cfg.enabled || !cfg.ruleCameraPhotoBoom) return;

        String[] p = payload.split(",");
        if (p.length < 14) return;
        double camX, camY, camZ;
        double fwdX, fwdY, fwdZ;
        double rightX, rightY, rightZ;
        double upX, upY, upZ;
        double tanV, tanH;
        try {
            camX = Double.parseDouble(p[0]);
            camY = Double.parseDouble(p[1]);
            camZ = Double.parseDouble(p[2]);
            fwdX = Double.parseDouble(p[3]);
            fwdY = Double.parseDouble(p[4]);
            fwdZ = Double.parseDouble(p[5]);
            rightX = Double.parseDouble(p[6]);
            rightY = Double.parseDouble(p[7]);
            rightZ = Double.parseDouble(p[8]);
            upX = Double.parseDouble(p[9]);
            upY = Double.parseDouble(p[10]);
            upZ = Double.parseDouble(p[11]);
            tanV = Double.parseDouble(p[12]);
            tanH = Double.parseDouble(p[13]);
        } catch (Throwable ignored) {
            return;
        }

        class_3218 world = photographer.method_51469();
        if (world == null) return;

        double maxRange = 96.0;
        class_243 camPos = new class_243(camX, camY, camZ);
        class_238 scanBox = new class_238(
                camX - maxRange, camY - maxRange, camZ - maxRange,
                camX + maxRange, camY + maxRange, camZ + maxRange
        );

        List<class_1297> candidates = world.method_8335((class_1297) null, scanBox);
        if (candidates.isEmpty()) return;

        List<class_1297> captured = new ArrayList<>();
        for (class_1297 e : candidates) {
            if (e == null || e.method_31481() || e.method_7325()) continue;
            class_238 bb = e.method_5829();
            class_243 center = bb.method_1005();
            double dx = center.field_1352 - camX;
            double dy = center.field_1351 - camY;
            double dz = center.field_1350 - camZ;

            double z = dx * fwdX + dy * fwdY + dz * fwdZ;
            if (z < 0.45 || z > maxRange) continue;

            double x = dx * rightX + dy * rightY + dz * rightZ;
            double y = dx * upX + dy * upY + dz * upZ;
            double rad = Math.max(0.32, bb.method_17939() * 0.48);

            if (Math.abs(x) > z * tanH + rad) continue;
            if (Math.abs(y) > z * tanV + rad) continue;

            // Line-of-sight check so entities completely behind solid walls aren't exploded
            class_3965 hit = world.method_17742(new class_3959(
                    camPos, center,
                    class_3959.class_3960.field_17558, // COLLIDER
                    class_3959.class_242.field_1348,   // NONE
                    photographer
            ));
            if (hit != null && hit.method_17783() == class_239.class_240.field_1332) {
                double hitDistSq = hit.method_17784().method_1025(camPos);
                double entDistSq = center.method_1025(camPos);
                if (hitDistSq + 0.64 < entDistSq) {
                    continue;
                }
            }
            captured.add(e);
        }

        if (captured.isEmpty()) return;
        captured.sort(Comparator.comparingDouble(e -> e.method_5829().method_1005().method_1025(camPos)));

        class_1937.class_7867 srcType = cfg.breakBlocks
                ? class_1937.class_7867.field_40891 // TNT
                : class_1937.class_7867.field_40888; // NONE
        float power = Math.max(0.5f, cfg.explosionPower);
        int maxBlasts = Math.min(24, captured.size());

        for (int i = 0; i < maxBlasts; i++) {
            class_1297 e = captured.get(i);
            if (e.method_31481()) continue;
            if (e instanceof class_3222 sp && cfg.protectCreative && sp.method_7337()) {
                continue;
            }
            class_243 c = e.method_5829().method_1005();
            world.method_8437(null, c.field_1352, c.field_1351, c.field_1350, power, srcType);

            if (cfg.lethalBoost && e instanceof class_1309 living && !living.method_29504()) {
                boolean skipKill = (living instanceof class_3222 sp && sp.method_7337());
                if (!skipKill) {
                    class_1282 dmg = world.method_48963().method_48807((class_1927) null);
                    living.method_5643(dmg, 999.0f);
                }
            }
        }
    }

    private boolean isExempt(class_3222 sp, BoomConfig cfg) {
        if (sp == null || !BoomHubCompat.isEnabled(BoomBridge.MOD_ID)) return true;
        if (sp.method_7325()) return true; // Spectator exempt
        return cfg.protectCreative && sp.method_7337();
    }

    private boolean tryExplode(class_3222 sp, BoomConfig cfg) {
        return tryExplode(sp, cfg, false);
    }

    private boolean tryExplode(class_3222 sp, BoomConfig cfg, boolean isMouseClick) {
        Track t = tracks.computeIfAbsent(sp.method_5667(), k -> new Track());
        long nowMs = System.currentTimeMillis();
        if (t.inMenu || sp.method_29504() || nowMs < t.cooldownUntilMs || serverTicks < t.graceUntilTick) {
            return false;
        }
        if (isMouseClick && nowMs - t.lastClickBlastMs < 35L) {
            return false;
        }
        if (isMouseClick) {
            t.lastClickBlastMs = nowMs;
        }
        t.cooldownUntilTick = serverTicks + cfg.cooldownTicks;
        t.cooldownUntilMs = nowMs + cfg.cooldownTicks * 50L;

        class_3218 world = sp.method_51469();
        double x = sp.method_23317();
        double y = sp.method_23318();
        double z = sp.method_23321();

        // Place blast at open chest height slightly ahead of horizontal facing so:
        // 1) ground blocks never occlude the very first explosion (100% exposure immediately), and
        // 2) vanilla Shield blockedByShield() dot-product sees the blast in front of the player!
        double yawRad = Math.toRadians(sp.method_5791());
        double lookX = -Math.sin(yawRad);
        double lookZ = Math.cos(yawRad);
        double probeX = x + lookX * 0.28;
        double by = y + 0.85;
        double probeZ = z + lookZ * 0.28;
        class_2338 probePos = new class_2338((int) Math.floor(probeX), (int) Math.floor(by), (int) Math.floor(probeZ));
        boolean frontClear = world.method_8320(probePos).method_26220(world, probePos).method_1110();
        double offset = frontClear ? 0.28 : 0.05;
        double bx = x + lookX * offset;
        double bz = z + lookZ * offset;

        class_1937.class_7867 srcType = cfg.breakBlocks
                ? class_1937.class_7867.field_40891 // TNT
                : class_1937.class_7867.field_40888; // NONE
        world.method_8437(null, bx, by, bz, cfg.explosionPower, srcType);

        // Scale vertical launch height proportionally with explosionPower (0..100 -> up to sky-high blast!)
        if (cfg.explosionPower > 0.0f) {
            boolean shielded = !cfg.lethalBoost && sp.method_6039();
            double shieldScale = shielded ? 0.45 : 1.0;
            double launchVy = Math.min(8.5, (0.55 + Math.pow(cfg.explosionPower, 0.72) * 0.28) * shieldScale);
            var curVel = sp.method_18798();
            double horizBoost = Math.min(2.2, cfg.explosionPower * 0.015) * shieldScale;
            double ang = Math.random() * Math.PI * 2.0;
            sp.method_18800(
                    curVel.field_1352 + Math.cos(ang) * horizBoost,
                    Math.max(curVel.field_1351, launchVy),
                    curVel.field_1350 + Math.sin(ang) * horizBoost
            );
            sp.field_6007 = true; // velocityModified -> force S2C EntityVelocityUpdateS2CPacket!
        }

        if (cfg.lethalBoost && !sp.method_7337() && !sp.method_29504()) {
            class_1282 dmg = world.method_48963().method_48807((class_1927) null);
            sp.method_5643(dmg, 999.0f);
        }
        return true;
    }
}
