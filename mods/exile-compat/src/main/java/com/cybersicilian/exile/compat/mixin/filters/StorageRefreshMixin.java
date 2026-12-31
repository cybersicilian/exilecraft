package com.cybersicilian.exile.compat.mixin.filters;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "com.glodblock.github.extendedae.common.parts.base.PartSpecialStorageBus", remap = false)
public interface StorageRefreshMixin {
    @Invoker("forceUpdate") void exile$refreshPartition();
}
