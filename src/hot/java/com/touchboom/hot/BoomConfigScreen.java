package com.touchboom.hot;

import com.touchboom.shell.BoomHubCompat;
import com.touchboom.shell.BoomBridge;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_437;

/**
 * Clean, uncluttered primary configuration screen for TouchBoom ("碰啥炸啥挑战").
 * Keeps core rules + 0~100 Power Slider up front, and tucks extra rules into BoomAdvancedScreen.
 */
public class BoomConfigScreen extends class_437 {
    private final class_437 parent;
    private long openedAtMs = System.currentTimeMillis();

    public BoomConfigScreen(class_437 parent) {
        super(class_2561.method_43470("碰啥炸啥 · 爆炸挑战配置台"));
        this.parent = parent;
    }

    private void syncAndSave() {
        BoomConfig cfg = BoomConfig.get();
        cfg.save();
        BoomBridge.sendToServer("sync_cfg", cfg.toJson());
    }

    private void rebuild() {
        if (this.field_22787 != null) {
            BoomConfigScreen next = new BoomConfigScreen(this.parent);
            next.openedAtMs = this.openedAtMs;
            this.field_22787.method_1507(next);
        }
    }

    private void addSliderWithNudge(int x, int y, int w, int h, PixelSlider slider) {
        int btnW = 18;
        this.method_37063(new PixelButton(x, y, btnW, h, "-", PixelButton.THEME_SLATE, -1, false,
                () -> slider.nudgeSteps(-1, true)));
        this.method_37063(slider);
        this.method_37063(new PixelButton(x + w - btnW, y, btnW, h, "+", PixelButton.THEME_SLATE, -1, false,
                () -> slider.nudgeSteps(1, true)));
    }

    @Override
    protected void method_25426() {
        super.method_25426();
        BoomConfig cfg = BoomConfig.get();

        boolean hasCameraMod = FabricLoader.getInstance().isModLoaded("cncamera");
        int extraH = hasCameraMod ? 24 : 0;
        int panelW = Math.min(390, this.field_22789 - 16);
        int panelH = Math.min(230 + extraH, this.field_22790 - 16);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        // Unified Master Switch (single truth synced 2-way with F9 CnHubApi)
        boolean masterOn = BoomHubCompat.isEnabled(BoomBridge.MOD_ID);
        if (masterOn && !cfg.enabled) {
            cfg.enabled = true;
            cfg.save();
        }
        this.method_37063(new PixelButton(
                left + panelW - 126, top + 14, 112, 20,
                masterOn ? "总开关(F9联动): 开" : "总开关(F9联动): 关",
                masterOn ? PixelButton.THEME_EMERALD : PixelButton.THEME_CRIMSON,
                masterOn ? PixelUiHelper.ICON_CHECK : PixelUiHelper.ICON_CROSS,
                masterOn,
                () -> {
                    boolean next = !masterOn;
                    cfg.enabled = next;
                    cfg.save();
                    BoomBridge.sendToServer("master_enable", next ? "1" : "0");
                    class_310 mc = class_310.method_1551();
                    if (mc != null) {
                        BoomHubCompat.setEnabled(BoomBridge.MOD_ID, next, mc.method_1576(), true);
                    }
                    rebuild();
                }
        ));

        // 4 Core Checkboxes (2 x 2 clean grid with generous spacing)
        int colW = (panelW - 34) / 2;
        int col2X = left + 20 + colW;
        int r1Y = top + 60;
        int r2Y = top + 84;

        this.method_37063(new PixelCheckbox(left + 14, r1Y, colW, 20,
                "左键瞬间爆炸", 0xEF4444, () -> BoomConfig.get().ruleLeftClick,
                () -> { cfg.ruleLeftClick = !cfg.ruleLeftClick; syncAndSave(); }));
        this.method_37063(new PixelCheckbox(col2X, r1Y, colW, 20,
                "右键瞬间爆炸", 0xEF4444, () -> BoomConfig.get().ruleRightClick,
                () -> { cfg.ruleRightClick = !cfg.ruleRightClick; syncAndSave(); }));

        this.method_37063(new PixelCheckbox(left + 14, r2Y, colW, 20,
                "禁止向上看 (抬头就炸)", 0xF59E0B, () -> BoomConfig.get().ruleNoLookUp,
                () -> { cfg.ruleNoLookUp = !cfg.ruleNoLookUp; syncAndSave(); }));
        this.method_37063(new PixelCheckbox(col2X, r2Y, colW, 20,
                "禁止向下看 (低头就炸)", 0xF59E0B, () -> BoomConfig.get().ruleNoLookDown,
                () -> { cfg.ruleNoLookDown = !cfg.ruleNoLookDown; syncAndSave(); }));

        if (hasCameraMod) {
            int r3Y = top + 108;
            this.method_37063(new PixelCheckbox(left + 14, r3Y, panelW - 28, 20,
                    "拍照联动: 被拍到的任何实体爆炸 (含玩家自己)", 0xF97316,
                    () -> BoomConfig.get().ruleCameraPhotoBoom,
                    () -> { cfg.ruleCameraPhotoBoom = !cfg.ruleCameraPhotoBoom; syncAndSave(); }));
        }

        // Core Explosion Power Slider (0.0 ~ 100.0, supports dragging & -/+ buttons)
        int sliderW = panelW - 28;
        int sY = top + 124 + extraH;
        PixelSlider powerSlider = new PixelSlider(
                left + 14 + 21, sY, sliderW - 42, 22,
                "爆炸威力", 0.0, 100.0, 1.0, cfg.explosionPower,
                PixelButton.THEME_CRIMSON,
                v -> String.format("%.1f (范围 0~100)", v),
                v -> cfg.explosionPower = (float) v,
                this::syncAndSave
        );
        addSliderWithNudge(left + 14, sY, sliderW, 22, powerSlider);

        // Footer: Sub-menu button for Extra Rules/Advanced Sliders + Close button
        int footY = top + 166 + extraH;
        this.method_37063(new PixelButton(
                left + 14, footY, colW, 22,
                "更多触发与高级设置... >",
                PixelButton.THEME_AMETHYST, PixelUiHelper.ICON_BOLT, false,
                () -> {
                    if (this.field_22787 != null) {
                        this.field_22787.method_1507(new BoomAdvancedScreen(this));
                    }
                }
        ));
        this.method_37063(new PixelButton(
                col2X, footY, colW, 22,
                "完成并关闭",
                PixelButton.THEME_EMERALD, -1, false,
                this::method_25419
        ));
    }

    @Override
    public void method_25419() {
        if (this.field_22787 != null && this.parent != null) {
            this.field_22787.method_1507(this.parent);
        } else {
            super.method_25419();
        }
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        this.method_25420(ctx, mouseX, mouseY, delta);
        PixelUiHelper.pushOpenTransform(ctx, openedAtMs, this.field_22789, this.field_22790);

        BoomConfig cfg = BoomConfig.get();
        boolean hasCameraMod = FabricLoader.getInstance().isModLoaded("cncamera");
        int extraH = hasCameraMod ? 24 : 0;
        int panelW = Math.min(390, this.field_22789 - 16);
        int panelH = Math.min(230 + extraH, this.field_22790 - 16);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        boolean hubOn = BoomHubCompat.isEnabled(BoomBridge.MOD_ID);
        boolean masterOn = cfg.enabled && hubOn;
        PixelUiHelper.drawPanel(ctx, masterOn ? PixelUiHelper.PANEL_CRIMSON : PixelUiHelper.PANEL_SLATE,
                left, top, panelW, panelH);

        PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_BOMB, left + 14, top + 14, 16);
        ctx.method_25303(this.field_22793, "§c§l碰啥炸啥挑战 §7- 规则配置台", left + 35, top + 14, 0xFFFFFF);
        ctx.method_25303(this.field_22793,
                "§7配置热键: §e[" + BoomBridge.getConfigKeyLabel() + "] §7(随游戏按键设置实时同步)",
                left + 35, top + 27, 0xCBD5E1);

        ctx.method_25303(this.field_22793, "§6§l核心行为复选 §7(可自由勾选用哪些规则):", left + 14, top + 46, 0xFFFFFF);
        ctx.method_25303(this.field_22793, "§c§l爆炸威力滑块 §7(左键拖动 / 滚轮 / 点击两侧 - +):", left + 14, top + 111 + extraH, 0xFFFFFF);

        class_310 mc = class_310.method_1551();
        boolean inCreativeProtected = cfg.protectCreative && mc != null && mc.field_1724 != null && mc.field_1724.method_7337();
        String footerNote;
        if (!hubOn) {
            footerNote = "§c⚠ 当前在 F9 总控台处于「已静默」状态，点击右上角按钮即可一键激活！";
        } else if (inCreativeProtected) {
            footerNote = "§e⚠ 你当前处于创造模式且开启了「保护创造」，请切生存或去高级设置关闭！";
        } else {
            footerNote = "§7游玩画面 §a100% 纯净无 HUD§7；更多动作开关与冷却/容差已收纳进高级菜单。";
        }
        ctx.method_25303(this.field_22793, footerNote, left + 14, top + panelH - 18, 0x94A3B8);

        super.method_25394(ctx, mouseX, mouseY, delta);
        PixelUiHelper.popTransform(ctx);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
