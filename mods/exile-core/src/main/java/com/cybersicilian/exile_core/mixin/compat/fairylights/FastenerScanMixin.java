package com.cybersicilian.exile_core.mixin.compat.fairylights;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** 8.0.16 CapabilityHandler returns empty for every other block entity. Keep the
 * chunk walk, subclass dispatch, region test and collection event intact. */
@Mixin(targets = "za.co.infernos.fairylights.server.fastener.CollectFastenersEvent", remap = false)
abstract class FastenerScanMixin {
    @Unique private static final Class<?> exile$fastener = exile$fastenerType();

    @Unique private static Class<?> exile$fastenerType() {
        try {
            return Class.forName("za.co.infernos.fairylights.server.block.entity.FastenerBlockEntity",
                    false, FastenerScanMixin.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError failure) {
            return null;
        }
    }

    @WrapWithCondition(method = "accept(Lnet/minecraft/world/level/chunk/LevelChunk;)V", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lza/co/infernos/fairylights/server/fastener/CollectFastenersEvent;accept(Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
    private boolean exile$canAttach(@Coerce Object event, BlockEntity block) {
        return exile$fastener == null || exile$fastener.isInstance(block) || event.getClass() != FastenerScanMixin.class;
    }
}
