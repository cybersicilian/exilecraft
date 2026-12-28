package com.cybersicilian.exile_core.mixin.compat.chiselsandbits.samples;

import net.minecraft.core.Registry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "com.communi.suggestu.scena.forge.platform.registry.delegates.ForgeRegistryPlatformDelegate",
        remap = false)
public interface DelegateAccess {
    @Accessor("delegate") Registry<?> exile$sampleRegistry();
}
