package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.ICapabilityInvalidationListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Create 6 caches the handler between lookups, including in direct insert
 * and extract. Observe its actual target, so a claim can retire an already
 * connected funnel before the next transfer. NeoForge holds listeners weakly.
 */
@Pseudo
@Mixin(targets="com.simibubi.create.foundation.blockEntity.behaviour.inventory.CapManipulationBehaviourBase",remap=false)
abstract class CreateStoreWatchMixin {
    @Shadow protected abstract boolean onHandlerInvalidated();
    @Shadow private boolean findNewNextTick;
    @Unique private ICapabilityInvalidationListener exile$watch;
    @Unique private BlockPos exile$position;

    @WrapOperation(method="findNewCapability",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getCapability(Lnet/neoforged/neoforge/capabilities/BlockCapability;Lnet/minecraft/core/BlockPos;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object exile$watchTarget(Level world, BlockCapability<?,?> type, BlockPos pos, Object face,
                                      Operation<Object> original) {
        Object capability=original.call(world,type,pos,face);
        if (!(world instanceof ServerLevel level)
                || type!=Capabilities.ItemHandler.BLOCK && type!=Capabilities.FluidHandler.BLOCK) return capability;
        if (pos.equals(exile$position)) return capability;
        exile$watch=null;
        exile$position=null;
        if (capability!=null || KeptStores.claimed(level,pos)) {
            var at=pos.immutable();
            exile$position=at;
            exile$watch=()->{
                if (exile$position!=at) return false;
                onHandlerInvalidated();
                findNewNextTick=true;
                return true;
            };
            level.registerCapabilityListener(at,exile$watch);
        }
        return capability;
    }
}
