package com.touchboom.hot;

import com.touchboom.shell.BoomBridge;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;

/**
 * Secondary sub-screen for extra triggers, protection toggles, pitch tolerance, and cooldown sliders.
 */
public class BoomAdvancedScreen extends class_437 {
    private final class_437 parent;
    private long openedAtMs = System.currentTimeMillis();

    public BoomAdvancedScreen(class_437 parent) {
        super(class_2561.method_43470("碰啥炸啥 · 更多触发与高级设置"));
        this.parent = parent;
    }

    private void syncAndSave() {
        BoomConfig cfg = BoomConfig.get();
        cfg.save();
        BoomBridge.sendToServer("sync_cfg", cfg.toJson());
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

        int panelW = Math.min(400, this.field_22789 - 16);
        int panelH = Math.min(266, this.field_22790 - 16);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        int colW = (panelW - 34) / 2;
        int col2X = left + 20 + colW;

        // 8 independent checkboxes (4 rows x 2 columns)
        int y0 = top + 52;
        int stepY = 22;

        this.method_37063(new PixelCheckbox(left + 14, y0, colW, 19,
                "跳跃时瞬间爆炸", 0xEF4444, () -> BoomConfig.get().ruleJump,
                () -> { cfg.ruleJump = !cfg.ruleJump; syncAndSave(); }));
        this.method_37063(new PixelCheckbox(col2X, y0, colW, 19,
                "移动时瞬间爆炸", 0xEF4444, () -> BoomConfig.get().ruleMove,
                () -> { cfg.ruleMove = !cfg.ruleMove; syncAndSave(); }));

        this.method_37063(new PixelCheckbox(left + 14, y0 + stepY, colW, 19,
                "潜行(Shift)瞬间爆炸", 0xEF4444, () -> BoomConfig.get().ruleSneak,
                () -> { cfg.ruleSneak = !cfg.ruleSneak; syncAndSave(); }));
        this.method_37063(new PixelCheckbox(col2X, y0 + stepY, colW, 19,
                "丢弃物品(Q)瞬间爆炸", 0xEF4444, () -> BoomConfig.get().ruleDrop,
                () -> { cfg.ruleDrop = !cfg.ruleDrop; syncAndSave(); }));

        this.method_37063(new PixelCheckbox(left + 14, y0 + stepY * 2, colW, 19,
                "受到伤害时连锁爆炸", 0xEF4444, () -> BoomConfig.get().ruleHurt,
                () -> { cfg.ruleHurt = !cfg.ruleHurt; syncAndSave(); }));
        this.method_37063(new PixelCheckbox(col2X, y0 + stepY * 2, colW, 19,
                "强力必死 (爆炸必秒杀)", 0xF59E0B, () -> BoomConfig.get().lethalBoost,
                () -> { cfg.lethalBoost = !cfg.lethalBoost; syncAndSave(); }));

        this.method_37063(new PixelCheckbox(left + 14, y0 + stepY * 3, colW, 19,
                "爆炸破坏周围地形方块", 0xF59E0B, () -> BoomConfig.get().breakBlocks,
                () -> { cfg.breakBlocks = !cfg.breakBlocks; syncAndSave(); }));
        this.method_37063(new PixelCheckbox(col2X, y0 + stepY * 3, colW, 19,
                "保护创造模式免触发", 0x10B981, () -> BoomConfig.get().protectCreative,
                () -> { cfg.protectCreative = !cfg.protectCreative; syncAndSave(); }));

        // 2 wide sliders with [-] / [+] buttons: Pitch Tolerance & Cooldown
        int sliderW = panelW - 28;
        int slX = left + 14;
        int innerX = slX + 21;
        int innerW = sliderW - 42;

        int s1Y = top + 154;
        PixelSlider tolSlider = new PixelSlider(
                innerX, s1Y, innerW, 20,
                "视角容差 (0°=严格平视)", 0.0, 45.0, 0.5, cfg.pitchToleranceDeg,
                PixelButton.THEME_GOLD,
                v -> String.format("%.1f° (0~45°)", v),
                v -> cfg.pitchToleranceDeg = (float) v,
                this::syncAndSave
        );
        addSliderWithNudge(slX, s1Y, sliderW, 20, tolSlider);

        int s2Y = top + 180;
        PixelSlider cdSlider = new PixelSlider(
                innerX, s2Y, innerW, 20,
                "防连炸冷却", 0.0, 60.0, 0.5, cfg.cooldownTicks / 20.0,
                PixelButton.THEME_AMETHYST,
                v -> String.format("%.1f 秒 (0~60s)", v),
                v -> cfg.cooldownTicks = (int) Math.round(v * 20.0),
                this::syncAndSave
        );
        addSliderWithNudge(slX, s2Y, sliderW, 20, cdSlider);

        // Footer actions
        int footY = top + panelH - 34;
        this.method_37063(new PixelButton(
                left + 14, footY, colW, 21,
                "恢复默认规则",
                PixelButton.THEME_CRIMSON, -1, false,
                () -> {
                    cfg.resetDefaults();
                    BoomBridge.sendToServer("sync_cfg", cfg.toJson());
                    if (this.field_22787 != null) this.field_22787.method_1507(new BoomAdvancedScreen(this.parent));
                }
        ));
        this.method_37063(new PixelButton(
                col2X, footY, colW, 21,
                "< 返回主配置页",
                PixelButton.THEME_EMERALD, -1, true,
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

        int panelW = Math.min(400, this.field_22789 - 16);
        int panelH = Math.min(266, this.field_22790 - 16);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_SLATE, left, top, panelW, panelH);
        PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_BOLT, left + 14, top + 13, 16);
        ctx.method_25303(this.field_22793, "§e§l更多触发与高级参数 §7(支持复选与滑块微调)", left + 35, top + 16, 0xFFFFFF);
        ctx.method_25303(this.field_22793, "§6额外触发动作与安全选项 (独立复选):", left + 14, top + 38, 0xCBD5E1);
        ctx.method_25303(this.field_22793, "§b角度与冷却自由调节 (支持拖动 / 滚轮 / - + 微调):", left + 14, top + 140, 0xCBD5E1);

        super.method_25394(ctx, mouseX, mouseY, delta);
        PixelUiHelper.popTransform(ctx);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
