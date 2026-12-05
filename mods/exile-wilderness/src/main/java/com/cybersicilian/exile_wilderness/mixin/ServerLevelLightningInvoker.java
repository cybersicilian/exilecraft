package com.cybersicilian.exile_wilderness.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Reuse vanilla's exposed-rod and entity targeting for dry lightning. */
@Mixin(ServerLevel.class)
public interface ServerLevelLightningInvoker {
    @Invoker("findLightningTargetAround")
    BlockPos exileWilderness$lightningTarget(BlockPos pos);
}
