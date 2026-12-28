package com.cybersicilian.exile_core.mixin.compat.chiselsandbits.samples;

import net.minecraft.core.MappedRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = MappedRegistry.class, remap = false)
public interface FrozenAccess {
    @Accessor("frozen") boolean exile$sampleRegistryFrozen();
}
