package com.cybersicilian.exile_core.mixin.compat.create_submarine;

import com.cybersicilian.exile_core.budget.HullSettings;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.maxenonyme.createsubmarine.submarine.network.HullConfigSyncPayload", remap = false)
abstract class HullSyncMixin {
    // The 3.4.8 decoder puts a fresh (depth, chance) record into its private map for every block.
    // Float.equals collapses NaN payloads, so keep those records separate.
    @ModifyArg(method = "read", index = 1, require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object exile$shareRule(Object rule, @Local float chance,
            @Share("hullSettings") LocalRef<HullSettings.Palette> palette) {
        if (Float.isNaN(chance)) return rule;
        if (palette.get() == null) palette.set(new HullSettings.Palette());
        return palette.get().share(rule);
    }
}
