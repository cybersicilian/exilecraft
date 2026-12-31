package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.Obstruction;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryTrackerBehaviour;
import java.lang.ref.WeakReference;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = FunnelBlockEntity.class,remap = false)
abstract class FunnelJamMixin implements Obstruction {
    @Shadow private WeakReference<Entity> lastObserved;
    @Shadow private VersionedInventoryTrackerBehaviour invVersionTracker;
    @Shadow private int extractionCooldown;
    @org.spongepowered.asm.mixin.gen.Invoker("getEntityOverflowScanningArea")
    protected abstract AABB exile$mouth();

    @Override public boolean exile$clear(ServerPlayer p) {
        if (lastObserved==null || !Obstruction.moveAside(p,lastObserved.get(),exile$mouth())) return false;
        lastObserved=null;
        invVersionTracker.reset();
        extractionCooldown=0;
        return true;
    }
}
