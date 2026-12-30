package com.cybersicilian.exile_core.mixin;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Mob.class)
public interface CritterCall {
    @Invoker("getAmbientSound") SoundEvent exile$call();
}
