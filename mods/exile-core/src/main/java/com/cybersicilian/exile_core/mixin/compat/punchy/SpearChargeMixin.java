package com.cybersicilian.exile_core.mixin.compat.punchy;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import punchy.client.render.ToolTuning;
import punchy.client.state.SpearStateMachine;
import punchy.config.PunchyTuningConfig.CustomAnimationEntry;

/**
 * Punchy 3.2c merges item/group animations and defaults even for the per-frame yes/no charge check.
 * A merge only selects entries. If neither list contains a charge there is no reason to generate
 * the merge keys. Use the original merge for conflicts and read both live lists after every reload.
 */
@Mixin(value = SpearStateMachine.class, remap = false)
abstract class SpearChargeMixin {
    @Shadow
    private static boolean isSpearChargeType(CustomAnimationEntry entry) {
        throw new AssertionError();
    }

    @Unique
    private static boolean exile$hasCharge(List<CustomAnimationEntry> entries) {
        if (entries != null) {
            for (var entry : entries) if (isSpearChargeType(entry)) return true;
        }
        return false;
    }

    @Inject(method = "hasCustomSpearChargeAnimation(Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$charge(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        result.setReturnValue(exile$hasMergedCharge(ToolTuning.getCustomAnimationWithoutDefaults(stack),
                ToolTuningAccessor.exile$defaults()));
    }

    @Unique
    private static boolean exile$hasMergedCharge(List<CustomAnimationEntry> specific, List<CustomAnimationEntry> defaults) {
        if (specific == null || specific.isEmpty()) return exile$hasCharge(defaults);
        if (defaults == null || defaults.isEmpty()) return exile$hasCharge(specific);
        if (!exile$hasCharge(specific) && !exile$hasCharge(defaults)) return false;
        return exile$hasCharge(ToolTuningAccessor.exile$merge(specific, defaults));
    }
}
