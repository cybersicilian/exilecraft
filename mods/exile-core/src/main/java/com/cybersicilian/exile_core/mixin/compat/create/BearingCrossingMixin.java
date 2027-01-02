package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.infinity.EnginePart;
import com.cybersicilian.exile_core.infinity.InfinityField;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.SignalEdgeGroup;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The leading wheel just crossed a signal. Inspect its *prior* occupancy before Create records the new
 * group. Progress travels with one unfinished part, not with a clock or a station. */
@Mixin(value = Train.class, remap = false)
abstract class BearingCrossingMixin {
    @WrapOperation(method = "lambda$frontSignalListener$14", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/trains/entity/Train;occupy(Ljava/util/UUID;Ljava/util/UUID;)Z"))
    private boolean exile$cross(Train train, UUID groupId, UUID signalId, Operation<Boolean> original) {
        SignalEdgeGroup group = Create.RAILWAYS.signalEdgeGroups.get(groupId);
        boolean own = group != null && !group.isOccupiedUnless(train)
                && (group.trains.contains(train) || group.intersectingResolved.stream().anyMatch(g -> g.trains.contains(train)));
        boolean occupied = original.call(train, groupId, signalId);
        if (own && signalId.equals(train.occupiedSignalBlocks.get(groupId)) && Math.abs(train.speed) >= 0.25)
            exile$finish(train, signalId);
        return occupied;
    }

    private static void exile$finish(Train train, UUID signalId) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || train.graph == null) return;
        SignalBoundary signal = train.graph.getPoint(com.simibubi.create.content.trains.graph.EdgePointType.SIGNAL, signalId);
        if (signal == null || signal.edgeLocation == null) return;
        var a = signal.edgeLocation.getFirst();
        var b = signal.edgeLocation.getSecond();
        if (a == null || b == null || !a.getDimension().equals(b.getDimension())) return;
        var level = server.getLevel(a.getDimension());
        if (level == null || !InfinityField.contains(level, BlockPos.containing(a.getLocation().lerp(b.getLocation(), 0.5)),
                "infinite_coupling")) return;
        for (var carriage : train.carriages) {
            if (carriage.storage == null || carriage.storage.getAllItems() == null) continue;
            var cargo = carriage.storage.getAllItems();
            for (int slot = 0; slot < cargo.getSlots(); slot++) {
                var stack = cargo.getStackInSlot(slot);
                if (stack.getCount() != 1 || !stack.is(EnginePart.UNFINISHED_BEARING.stack().getItem())) continue;
                var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
                int trips = data.hasUUID("train") && train.id.equals(data.getUUID("train"))
                        && data.hasUUID("crossing") && signalId.equals(data.getUUID("crossing"))
                        ? data.getInt("passes") : 0;
                ItemStack next;
                if (trips >= 2) {
                    next = EnginePart.GRAVITATIONAL_BEARING.stack();
                } else {
                    data.putUUID("train", train.id);
                    data.putUUID("crossing", signalId);
                    data.putInt("passes", trips + 1);
                    next = stack.copy();
                    next.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
                }
                if (!cargo.isItemValid(slot, next)) continue;
                cargo.setStackInSlot(slot, next);
            }
        }
    }
}
