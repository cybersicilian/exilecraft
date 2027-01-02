package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.infinity.InfinityField;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.trains.entity.Navigation;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.SignalEdgeGroup;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Create already excludes the train itself from crash tests. A crossing can still block its own route
 * during path search, which asks whether the signal group is occupied by anyone. Keep other trains,
 * reservations and forced red signals binding. */
@Mixin(value = Navigation.class, remap = false)
abstract class InfiniteCouplingMixin {
    @Shadow public Train train;

    @WrapOperation(method = "search", at = @At(value = "INVOKE", target =
            "Lcom/simibubi/create/content/trains/signal/SignalEdgeGroup;isOccupiedUnless(Lcom/simibubi/create/content/trains/signal/SignalBoundary;)Z"))
    private boolean exile$ownCrossing(SignalEdgeGroup group, SignalBoundary boundary, Operation<Boolean> original) {
        boolean occupied = original.call(group, boundary);
        if (!occupied || train == null || group.isOccupiedUnless(train)) return occupied;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || boundary.edgeLocation == null) return occupied;
        var a = boundary.edgeLocation.getFirst();
        var b = boundary.edgeLocation.getSecond();
        if (a == null || b == null || !a.getDimension().equals(b.getDimension())) return occupied;
        var level = server.getLevel(a.getDimension());
        return level == null || !InfinityField.contains(level,
                BlockPos.containing(a.getLocation().lerp(b.getLocation(), 0.5)), "infinite_coupling");
    }
}
