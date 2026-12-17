package com.touchboom.shell.mixin;

import com.touchboom.shell.BoomBridge;
import net.minecraft.class_310;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Captures in-world left click (doAttack) and right click (doItemUse) even in thin air,
 * only when no GUI screen is open so clicking menus never triggers explosions.
 */
@Mixin(value = class_310.class, remap = false)
public class TouchBoomClientMixin {
    @Inject(method = "method_1536()Z", at = @At("HEAD"))
    private void touchboom$onDoAttack(CallbackInfoReturnable<Boolean> cir) {
        class_310 mc = (class_310) (Object) this;
        if (mc != null && mc.field_1724 != null && !BoomBridge.isExemptOwnMenu(mc.field_1755)) {
            BoomBridge.onClientLeftClickAttack();
        }
    }

    @Inject(method = "method_1583()V", at = @At("HEAD"))
    private void touchboom$onDoItemUse(CallbackInfo ci) {
        class_310 mc = (class_310) (Object) this;
        if (mc != null && mc.field_1724 != null && !BoomBridge.isExemptOwnMenu(mc.field_1755)) {
            BoomBridge.onClientRightClickUse();
        }
    }
}
