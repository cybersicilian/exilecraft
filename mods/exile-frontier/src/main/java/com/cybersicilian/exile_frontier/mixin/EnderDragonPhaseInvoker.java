package com.cybersicilian.exile_frontier.mixin;

import net.minecraft.world.entity.boss.enderdragon.phases.DragonPhaseInstance;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Vanilla's own way of adding a dragon phase, which it keeps private; the Seal's dragon flies in one of ours (#2295). */
@Mixin(EnderDragonPhase.class)
public interface EnderDragonPhaseInvoker {
    @Invoker("create")
    static <T extends DragonPhaseInstance> EnderDragonPhase<T> exileFrontier$create(Class<T> phase, String name) {
        throw new AssertionError();
    }
}
