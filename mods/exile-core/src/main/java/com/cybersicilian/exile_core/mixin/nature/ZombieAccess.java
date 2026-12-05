package com.cybersicilian.exile_core.mixin.nature;

import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Whether daylight burns a zombie, for the Bestiary's traits. */
@Mixin(Zombie.class)
public interface ZombieAccess {
    @Invoker("isSunSensitive")
    boolean exile$burnsByDay();
}
