package com.cybersicilian.exile_core.mixin.compat.createaddition;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "com.mrh0.createaddition.energy.InternalEnergyStorage", remap = false)
public interface MotorEnergyAccess {
    @Invoker("internalConsumeEnergy")
    int exile_core$consume(int amount);
}
