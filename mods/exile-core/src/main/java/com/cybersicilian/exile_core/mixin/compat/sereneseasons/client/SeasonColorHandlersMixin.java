package com.cybersicilian.exile_core.mixin.compat.sereneseasons.client;

import com.cybersicilian.exile_core.compat.sereneseasons.Seasons;
import com.google.common.collect.Multimap;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Collection;
import java.util.Collections;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import sereneseasons.api.season.Season;
import sereneseasons.season.SeasonColorHandlers;

/** Grass and leaves take the colours of the season where they grow (docs/sky.md § Seasons). */
@Mixin(value = SeasonColorHandlers.class, remap = false)
public abstract class SeasonColorHandlersMixin {
    @org.spongepowered.asm.mixin.Unique
    private static final boolean exile$tints = Boolean.parseBoolean(System.getProperty("exilecraft.optimize.tints", "true"));

    @ModifyExpressionValue(method = "resolveColors",
            at = @At(value = "INVOKE", target = "Lsereneseasons/api/season/ISeasonState;getSubSeason()Lsereneseasons/api/season/Season$SubSeason;"))
    private static Season.SubSeason exile$local(Season.SubSeason levels, @Local(argsOnly = true, ordinal = 0) double x,
                                                @Local(argsOnly = true, ordinal = 1) double z) {
        Level level = Minecraft.getInstance().level;
        return level == null ? levels : Seasons.subSeason(level, x, z, levels);
    }

    // Serene Seasons 10.1 iterates overrides at every tint sample. A missing key makes
    // HashMultimap build a throwaway set and live view. Never cache across registrations.
    @WrapOperation(method = "resolveColors", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lcom/google/common/collect/Multimap;get(Ljava/lang/Object;)Ljava/util/Collection;"))
    private static Collection<?> exile$colorOverrides(Multimap<?, ?> overrides, Object type,
            Operation<Collection<?>> original) {
        if (exile$tints && !overrides.containsKey(type)) return Collections.emptySet();
        return original.call(overrides, type);
    }
}
