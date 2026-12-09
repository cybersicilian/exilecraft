package com.cybersicilian.exile.compat.mixin.enhancedcelestials;

import java.util.Map;
import net.minecraft.world.entity.MobCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enhanced Celestials answers "how much does this moon multiply this mob category's spawns" on every spawn check by
 * looking the modifier up, wrapping it in an Optional, mapping it to a map and boxing a default Double: 2.7% of the
 * server thread on its own in the 4 Dec runs (#2261 item 12). A lunar event's modifiers are fixed once it is built
 * from its datapack (a reload builds new events), so each event now keeps one double per category, filled the first
 * time it is asked and dropped if its modifiers are set up again. Same numbers, no allocation per call.
 */
@Pseudo
@Mixin(targets = "dev.corgitaco.enhancedcelestials2core.api.lunarevent.LunarEvent", remap = false)
public abstract class SpawnMultiplierMemoMixin {
    @Unique
    private volatile double[] exile_compat$spawnMultipliers;

    @Shadow(remap = false)
    public abstract Map<MobCategory, Double> getSpawnCategoryMultiplier();

    /**
     * @author exilecraft (#2261)
     * @reason Same answer as the original, read from a per-event table instead of rebuilt per spawn check.
     */
    @Overwrite(remap = false)
    public double getSpawnMultiplierForMonsterCategory(MobCategory category) {
        double[] table = exile_compat$spawnMultipliers;
        if (table == null) {
            Map<MobCategory, Double> byCategory = getSpawnCategoryMultiplier();
            MobCategory[] all = MobCategory.values();
            table = new double[all.length];
            for (MobCategory each : all) {
                Double multiplier = byCategory.get(each);
                table[each.ordinal()] = multiplier == null ? 1.0D : multiplier;
            }
            exile_compat$spawnMultipliers = table;
        }
        return table[category.ordinal()];
    }

    @Inject(method = "setupModifiers()V", at = @At("TAIL"), remap = false)
    private void exile_compat$forgetMultipliers(CallbackInfo ci) {
        exile_compat$spawnMultipliers = null;
    }
}
