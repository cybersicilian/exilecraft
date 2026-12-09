package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** An effect's ticks left (vanilla's private setter), for the {@code effect_time} passives as the effect lands. */
@Mixin(MobEffectInstance.class)
public interface MobEffectInstanceAccess {
    @Accessor("duration")
    void exile$setDuration(int ticks);
}
