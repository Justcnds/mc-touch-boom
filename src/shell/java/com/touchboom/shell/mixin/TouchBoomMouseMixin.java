package com.touchboom.shell.mixin;

import com.touchboom.shell.BoomBridge;
import net.minecraft.class_310;
import net.minecraft.class_312;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures every physical mouse left/right click anywhere in Minecraft (in-world, Inventory,
 * Chests, ESC pause menu, Options, Chat, etc.), exempting ONLY TouchBoom's and CnHub's own menus.
 */
@Mixin(value = class_312.class, remap = false)
public abstract class TouchBoomMouseMixin {
    @Shadow
    @Final
    private class_310 field_1779;

    @Inject(method = "method_1601(JIII)V", at = @At("HEAD"))
    private void touchboom$onRawMouseButton(long window, int button, int action, int mods, CallbackInfo ci) {
        if (action != GLFW.GLFW_PRESS) return;
        class_310 mc = this.field_1779;
        if (mc == null || mc.field_1724 == null || mc.method_22683() == null) return;
        if (window != mc.method_22683().method_4490()) return;

        if (BoomBridge.isExemptOwnMenu(mc.field_1755)) {
            BoomBridge.markExemptMenuClickNow();
            return;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            BoomBridge.onClientLeftClickAttack();
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            BoomBridge.onClientRightClickUse();
        }
    }
}
